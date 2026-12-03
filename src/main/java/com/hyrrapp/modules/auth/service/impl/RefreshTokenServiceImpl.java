package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.RefreshTokenResult;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.RefreshToken;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.RefreshTokenRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import jakarta.annotation.PostConstruct;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final JwtTokenProvider tokenProvider;
    private final AuthSecurityAuditLogger auditLogger;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${hyrrapp.jwt.refresh-token-expiration-ms:604800000}")
    private long refreshTokenExpirationMs; // Default: 7 days

    @PostConstruct
    void validateRefreshTokenConfiguration() {
        if (refreshTokenExpirationMs <= 0) {
            throw new IllegalStateException("Refresh token expiration must be greater than zero");
        }
    }

    @Override
    @Transactional
    public RefreshTokenResult createRefreshToken(User user, HttpServletRequest request) {
        return createRefreshToken(user, request, UUID.randomUUID().toString());
    }

    @Override
    @Transactional
    public RefreshTokenResult createRefreshToken(User user, HttpServletRequest request, String sessionId) {
        return createRefreshToken(user, request, sessionId, null);
    }

    /**
     * Creates a refresh credential whose lifetime cannot exceed the session's
     * original absolute expiry. Rotating a token must not extend that boundary.
     */
    private RefreshTokenResult createRefreshToken(
            User user,
            HttpServletRequest request,
            String sessionId,
            Instant absoluteSessionExpiry) {
        if (user == null) {
            throw new IllegalArgumentException("User cannot be null when creating refresh token");
        }
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("Session ID is required when creating a refresh token");
        }

        // Generate 64 cryptographically secure random bytes (>512 bits of entropy)
        byte[] randomBytes = new byte[64];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        String tokenHash = hashToken(rawToken);
        Instant now = Instant.now();
        Instant expiresAt = now.plusMillis(refreshTokenExpirationMs);
        if (absoluteSessionExpiry != null && absoluteSessionExpiry.isBefore(expiresAt)) {
            expiresAt = absoluteSessionExpiry;
        }
        if (!expiresAt.isAfter(now)) {
            throw new IllegalStateException("Cannot issue a refresh token for an expired session");
        }

        String ip = extractClientIp(request);
        String userAgent = extractUserAgent(request);

        RefreshToken entity = RefreshToken.builder()
                .user(user)
                .sessionId(sessionId)
                .tokenHash(tokenHash)
                .expiresAt(expiresAt)
                .revoked(false)
                .createdAt(now)
                .createdByIp(ip)
                .userAgent(userAgent)
                .build();

        RefreshToken saved = refreshTokenRepository.save(entity);

        auditLogger.logSecurityEvent(
                AuthSecurityAuditLogger.EventType.TOKEN_ISSUED,
                user.getEmail(),
                AuthSecurityAuditLogger.Outcome.SUCCESS,
                "Issued new refresh token expiring at " + expiresAt,
                request
        );

        return RefreshTokenResult.builder()
                .rawToken(rawToken)
                .tokenHash(tokenHash)
                .sessionId(sessionId)
                .expiresAt(expiresAt)
                .entity(saved)
                .build();
    }

    @Override
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse rotateRefreshToken(String rawRefreshToken, HttpServletRequest request) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            auditLogger.logSecurityEvent(
                    AuthSecurityAuditLogger.EventType.TOKEN_REFRESHED,
                    "anonymous",
                    AuthSecurityAuditLogger.Outcome.FAILURE,
                    "Missing refresh token in request",
                    request
            );
            throw new UnauthorizedException("Refresh token is required");
        }

        String presentedHash = hashToken(rawRefreshToken.trim());
        // Serialize rotations of the same credential. Without a row lock, two
        // concurrent requests can both observe an active token and mint siblings.
        RefreshToken tokenRecord = refreshTokenRepository.findByTokenHashForUpdate(presentedHash)
                .orElse(null);

        // Case 1: Refresh token does not exist in the database
        if (tokenRecord == null) {
            auditLogger.logSecurityEvent(
                    AuthSecurityAuditLogger.EventType.TOKEN_REFRESHED,
                    "anonymous",
                    AuthSecurityAuditLogger.Outcome.FAILURE,
                    "Invalid refresh token: hash not found",
                    request
            );
            throw new UnauthorizedException("Invalid refresh token");
        }

        User user = tokenRecord.getUser();

        // Case 2: Refresh token is already revoked or previously rotated (REPLAY ATTACK)
        if (tokenRecord.isRevoked()) {
            if (!"ROTATED".equals(tokenRecord.getRevokedReason())) {
                throw new UnauthorizedException("Invalid or revoked refresh token. Please sign in again.");
            }
            auditLogger.logSecurityEvent(
                    AuthSecurityAuditLogger.EventType.TOKEN_REPLAY_ATTACK_DETECTED,
                    user.getEmail(),
                    AuthSecurityAuditLogger.Outcome.SECURITY_ALERT,
                    "A previously rotated refresh credential was presented; all active sessions were revoked.",
                    request
            );

            // Breach containment: Invalidate ALL active refresh tokens for this compromised identity
            int revokedCount = refreshTokenRepository.revokeAllForUser(user, Instant.now(), "SUSPECTED_TOKEN_REPLAY_ATTACK");
            userRepository.incrementCredentialVersion(user.getId());
            log.error("Breach containment executed: Revoked {} tokens for user ID {}", revokedCount, user.getId());

            throw new UnauthorizedException("Invalid or revoked refresh token. Please sign in again.");
        }

        // Case 3: Token is expired
        if (tokenRecord.isExpired()) {
            tokenRecord.setRevoked(true);
            tokenRecord.setRevokedAt(Instant.now());
            tokenRecord.setRevokedReason("EXPIRED");
            refreshTokenRepository.save(tokenRecord);

            auditLogger.logSecurityEvent(
                    AuthSecurityAuditLogger.EventType.TOKEN_REFRESHED,
                    user.getEmail(),
                    AuthSecurityAuditLogger.Outcome.FAILURE,
                    "Expired refresh token presented",
                    request
            );
            throw new UnauthorizedException("Refresh token has expired. Please log in again.");
        }

        // Case 4: User account status verification
        if (!user.isActive() || user.isDeleted()) {
            tokenRecord.setRevoked(true);
            tokenRecord.setRevokedAt(Instant.now());
            tokenRecord.setRevokedReason("USER_INACTIVE");
            refreshTokenRepository.save(tokenRecord);

            auditLogger.logSecurityEvent(
                    AuthSecurityAuditLogger.EventType.ACCOUNT_LOCKED_OR_DISABLED,
                    user.getEmail(),
                    AuthSecurityAuditLogger.Outcome.FAILURE,
                    "Account is disabled or deactivated",
                    request
            );
            throw new UnauthorizedException("User account is inactive or disabled");
        }

        // Single-use token rotation: Create successor refresh token
        RefreshTokenResult newResult = createRefreshToken(
                user, request, tokenRecord.getSessionId(), tokenRecord.getExpiresAt());

        // Mark current token rotated and link to successor hash
        tokenRecord.setRevoked(true);
        tokenRecord.setRevokedAt(Instant.now());
        tokenRecord.setRevokedReason("ROTATED");
        tokenRecord.setReplacedByHash(newResult.getTokenHash());
        refreshTokenRepository.save(tokenRecord);

        // Issue new JWT access token
        UserPrincipal principal = UserPrincipal.create(user);
        String newAccessToken = tokenProvider.generateTokenFromUserDetails(principal, tokenRecord.getSessionId());

        auditLogger.logSecurityEvent(
                AuthSecurityAuditLogger.EventType.TOKEN_REFRESHED,
                user.getEmail(),
                AuthSecurityAuditLogger.Outcome.SUCCESS,
                "Successfully rotated refresh token and issued new access token",
                request
        );

        return AuthResponse.of(
                newAccessToken,
                newResult.getRawToken(),
                tokenProvider.getExpirationMs(),
                UserResponse.fromEntity(user)
        );
    }

    @Override
    @Transactional
    public void revokeToken(String rawRefreshToken, String reason) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) return;

        String presentedHash = hashToken(rawRefreshToken.trim());
        refreshTokenRepository.findByTokenHashForUpdate(presentedHash).ifPresent(record -> {
            if (record.getSessionId() != null && !record.getSessionId().isBlank()) {
                String email = record.getUser().getEmail();
                String sessionId = record.getSessionId();
                String revocationReason = reason != null ? reason : "MANUAL_REVOCATION";
                int revoked = revokeSessionFamilyUntilStable(email, sessionId, revocationReason);
                if (revoked > 0) {
                    auditLogger.logSecurityEvent(
                            AuthSecurityAuditLogger.EventType.TOKEN_REVOKED,
                            email,
                            AuthSecurityAuditLogger.Outcome.SUCCESS,
                            "Refresh session family revoked: " + revocationReason,
                            null
                    );
                }
                return;
            }
            if (!record.isRevoked()) {
                record.setRevoked(true);
                record.setRevokedAt(Instant.now());
                record.setRevokedReason(reason != null ? reason : "MANUAL_REVOCATION");
                refreshTokenRepository.save(record);

                auditLogger.logSecurityEvent(
                        AuthSecurityAuditLogger.EventType.TOKEN_REVOKED,
                        record.getUser().getEmail(),
                        AuthSecurityAuditLogger.Outcome.SUCCESS,
                        "Token revoked: " + record.getRevokedReason(),
                        null
                );
            }
        });
    }

    @Override
    @Transactional
    public void revokeAllUserTokens(Long userId, String reason) {
        if (userId == null) return;
        userRepository.findById(userId).ifPresent(user -> {
            refreshTokenRepository.revokeAllForUser(user, Instant.now(), reason != null ? reason : "REVOKE_ALL");
            auditLogger.logSecurityEvent(
                    AuthSecurityAuditLogger.EventType.TOKEN_REVOKED,
                    user.getEmail(),
                    AuthSecurityAuditLogger.Outcome.SUCCESS,
                    "All refresh tokens revoked for user: " + reason,
                    null
            );
        });
    }

    private int revokeSessionFamilyUntilStable(String email, String sessionId, String reason) {
        int totalRevoked = 0;
        int consecutiveEmptyPasses = 0;
        for (int pass = 0; pass < 10 && consecutiveEmptyPasses < 2; pass++) {
            int revoked = refreshTokenRepository.revokeSession(email, sessionId, Instant.now(), reason);
            totalRevoked += revoked;
            consecutiveEmptyPasses = revoked == 0 ? consecutiveEmptyPasses + 1 : 0;
        }
        return totalRevoked;
    }

    @Override
    public String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm must be available in JVM runtime", e);
        }
    }

    @Scheduled(cron = "${hyrrapp.jwt.refresh-token-cleanup-cron:0 0 3 * * ?}")
    @Transactional
    public void cleanupOldTokens() {
        // Retain revoked/expired tokens for 30 days for forensics, then prune
        Instant threshold = Instant.now().minus(30, ChronoUnit.DAYS);
        int deleted = refreshTokenRepository.deleteOldTokens(threshold);
        if (deleted > 0) {
            log.info("Cleaned up {} historical refresh tokens older than 30 days", deleted);
        }
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String ip = request.getRemoteAddr();
        if (ip == null || ip.isBlank()) return "127.0.0.1";
        if ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) {
            return "127.0.0.1";
        }
        return ip.length() > 45 ? ip.substring(0, 45) : ip;
    }

    private String extractUserAgent(HttpServletRequest request) {
        if (request == null) return "Unknown";
        String ua = request.getHeader("User-Agent");
        if (ua == null || ua.isBlank()) return "Unknown";
        return ua.length() > 500 ? ua.substring(0, 500) : ua;
    }
}

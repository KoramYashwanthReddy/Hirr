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
import java.util.Base64;
import java.util.HexFormat;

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

    @Override
    @Transactional
    public RefreshTokenResult createRefreshToken(User user, HttpServletRequest request) {
        if (user == null) {
            throw new IllegalArgumentException("User cannot be null when creating refresh token");
        }

        // Generate 64 cryptographically secure random bytes (>512 bits of entropy)
        byte[] randomBytes = new byte[64];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        String tokenHash = hashToken(rawToken);
        Instant now = Instant.now();
        Instant expiresAt = now.plusMillis(refreshTokenExpirationMs);

        String ip = extractClientIp(request);
        String userAgent = extractUserAgent(request);

        RefreshToken entity = RefreshToken.builder()
                .user(user)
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
        RefreshToken tokenRecord = refreshTokenRepository.findByTokenHash(presentedHash)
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
            auditLogger.logSecurityEvent(
                    AuthSecurityAuditLogger.EventType.TOKEN_REPLAY_ATTACK_DETECTED,
                    user.getEmail(),
                    AuthSecurityAuditLogger.Outcome.SECURITY_ALERT,
                    "Replay attack detected! Reused token hash=" + presentedHash + " replacedBy=" + tokenRecord.getReplacedByHash(),
                    request
            );

            // Breach containment: Invalidate ALL active refresh tokens for this compromised identity
            int revokedCount = refreshTokenRepository.revokeAllForUser(user, Instant.now(), "SUSPECTED_TOKEN_REPLAY_ATTACK");
            log.error("Breach containment executed: Revoked {} tokens for user ID {}", revokedCount, user.getId());

            throw new UnauthorizedException("Invalid or revoked refresh token. All active sessions have been invalidated for security.");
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
        RefreshTokenResult newResult = createRefreshToken(user, request);

        // Mark current token rotated and link to successor hash
        tokenRecord.setRevoked(true);
        tokenRecord.setRevokedAt(Instant.now());
        tokenRecord.setRevokedReason("ROTATED");
        tokenRecord.setReplacedByHash(newResult.getTokenHash());
        refreshTokenRepository.save(tokenRecord);

        // Issue new JWT access token
        UserPrincipal principal = UserPrincipal.create(user);
        String newAccessToken = tokenProvider.generateTokenFromUserDetails(principal);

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
        refreshTokenRepository.findByTokenHash(presentedHash).ifPresent(record -> {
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
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if ("0:0:0:0:0:0:0:1".equals(ip) || ip == null) {
            return "127.0.0.1";
        }
        if (ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    private String extractUserAgent(HttpServletRequest request) {
        if (request == null) return "Unknown";
        String ua = request.getHeader("User-Agent");
        if (ua == null || ua.isBlank()) return "Unknown";
        return ua.length() > 500 ? ua.substring(0, 500) : ua;
    }
}

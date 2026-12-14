package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.identity.dto.AuthResponse;
import com.hyrrapp.identity.dto.UserResponse;
import com.hyrrapp.identity.entity.IdentityRefreshToken;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.repository.IdentityRefreshTokenRepository;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import com.hyrrapp.identity.security.IdentityJwtTokenProvider;
import com.hyrrapp.identity.security.IdentityUserPrincipal;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdentityRefreshTokenService {

    private final IdentityRefreshTokenRepository refreshTokenRepository;
    private final IdentityJwtTokenProvider tokenProvider;
    private final IdentityUserRepository userRepository;
    private final IdentityAuditRecorder auditRecorder;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${hyrrapp.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    @PostConstruct
    void validateRefreshConfiguration() {
        if (refreshExpirationMs <= 0) {
            throw new IllegalStateException("Refresh token expiration must be greater than zero");
        }
    }

    public static String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not supported", e);
        }
    }

    @Transactional
    public String createRefreshToken(IdentityUser user, HttpServletRequest request) {
        return createRefreshCredential(user, request).rawToken();
    }

    @Transactional
    public IssuedRefreshCredential createRefreshCredential(IdentityUser user, HttpServletRequest request) {
        String rawToken = generateRawToken();
        String tokenHash = hashToken(rawToken);

        String ip = getClientIp(request);
        String userAgent = request != null ? request.getHeader("User-Agent") : "unknown";

        IdentityRefreshToken refreshToken = IdentityRefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .revoked(false)
                .createdByIp(ip)
                .userAgent(userAgent != null && userAgent.length() > 500 ? userAgent.substring(0, 500) : userAgent)
                .build();

        IdentityRefreshToken savedToken = refreshTokenRepository.save(refreshToken);
        log.info("Created refresh token for user ID {}", user.getId());
        return new IssuedRefreshCredential(rawToken, savedToken.getId());
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse rotateRefreshToken(String rawRefreshToken, HttpServletRequest request) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BadRequestException("Refresh token is required");
        }

        String tokenHash = hashToken(rawRefreshToken.trim());
        IdentityRefreshToken token = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (token.isRevoked()) {
            if (!"ROTATED".equals(token.getRevokedReason())) {
                throw new UnauthorizedException("Invalid or revoked refresh token. Please sign in again.");
            }
            // Replay attack detection: revoke all tokens for this user!
            Long userId = token.getUser().getId();
            String userEmail = token.getUser().getEmail();
            log.warn("Refresh token replay detected for user ID {}; revoking active sessions", userId);
            refreshTokenRepository.revokeAllByUserId(userId, Instant.now(), "REPLAY_ATTACK_DETECTED");
            userRepository.incrementCredentialVersion(userId);
            auditRecorder.record("REFRESH_TOKEN_REPLAY", userEmail, "FAILURE",
                    "Refresh-token replay detected; all sessions revoked", getClientIp(request));
            throw new UnauthorizedException("Invalid or revoked refresh token. Please sign in again.");
        }

        if (token.isExpired()) {
            token.setRevoked(true);
            token.setRevokedAt(Instant.now());
            token.setRevokedReason("TOKEN_EXPIRED");
            refreshTokenRepository.save(token);
            auditRecorder.record("REFRESH_TOKEN_EXPIRED", token.getUser().getEmail(), "FAILURE",
                    "Expired refresh token presented", getClientIp(request));
            throw new UnauthorizedException("Refresh token has expired");
        }

        IdentityUser user = token.getUser();
        if (!user.isEnabled()) {
            throw new UnauthorizedException("User account is disabled");
        }

        // Issue successor token
        String newRawToken = generateRawToken();
        String newTokenHash = hashToken(newRawToken);

        String ip = getClientIp(request);
        String userAgent = request != null ? request.getHeader("User-Agent") : "unknown";

        IdentityRefreshToken successorToken = IdentityRefreshToken.builder()
                .user(user)
                .sessionId(token.getSessionId())
                .tokenHash(newTokenHash)
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .revoked(false)
                .createdByIp(ip)
                .userAgent(userAgent != null && userAgent.length() > 500 ? userAgent.substring(0, 500) : userAgent)
                .build();

        successorToken = refreshTokenRepository.save(successorToken);

        // Mark old token revoked and chained
        token.setRevoked(true);
        token.setRevokedAt(Instant.now());
        token.setRevokedReason("ROTATED");
        token.setReplacedByHash(newTokenHash);
        refreshTokenRepository.save(token);

        // Generate new JWT
        IdentityUserPrincipal principal = IdentityUserPrincipal.create(user);
        String newAccessToken = tokenProvider.generateTokenFromUserDetails(principal, successorToken.getId());
        auditRecorder.record("REFRESH_TOKEN_ROTATED", user.getEmail(), "SUCCESS",
                "Refresh token rotated", getClientIp(request));

        return AuthResponse.of(
                newAccessToken,
                newRawToken,
                tokenProvider.getExpirationMs(),
                UserResponse.fromEntity(user)
        );
    }

    @Transactional
    public void revokeToken(String rawRefreshToken, String reason) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) return;
        refreshTokenRepository.findByTokenHashForUpdate(hashToken(rawRefreshToken.trim())).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.setRevoked(true);
                token.setRevokedAt(Instant.now());
                token.setRevokedReason(reason != null ? reason : "USER_LOGOUT");
                refreshTokenRepository.save(token);
            }
        });
    }

    private String generateRawToken() {
        byte[] bytes = new byte[64];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String getClientIp(HttpServletRequest request) {
        if (request == null || request.getRemoteAddr() == null || request.getRemoteAddr().isBlank()) {
            return "127.0.0.1";
        }
        String address = request.getRemoteAddr();
        if ("::1".equals(address) || "0:0:0:0:0:0:0:1".equals(address)) return "127.0.0.1";
        return address.length() > 45 ? address.substring(0, 45) : address;
    }

    @Transactional
    public void revokeAllUserTokens(Long userId, String reason) {
        if (userId != null) {
            refreshTokenRepository.revokeAllByUserId(userId, Instant.now(), reason != null ? reason : "USER_REVOKED");
            log.info("Revoked all refresh tokens for user ID {}", userId);
        }
    }

    @Scheduled(cron = "${hyrrapp.auth.refresh-token-cleanup-cron:0 25 3 * * ?}")
    @Transactional
    public void purgeExpiredTokens() {
        int deleted = refreshTokenRepository.deleteExpiredTokens(Instant.now());
        if (deleted > 0) {
            log.info("Purged {} expired identity refresh token records", deleted);
        }
    }

    @Transactional
    public boolean revokeUserSessionChain(Long userId, Long sessionId, String reason) {
        if (userId == null || sessionId == null) return false;

        IdentityRefreshToken token = refreshTokenRepository.findByIdForUpdate(sessionId).orElse(null);
        if (token == null || !userId.equals(token.getUser().getId())) return false;

        String revocationReason = reason != null ? reason : "USER_SESSION_REVOKED";
        Set<Long> visited = new HashSet<>();
        for (int count = 0; token != null && count < 10_000; count++) {
            if (token.getId() == null || !visited.add(token.getId())) {
                throw new IllegalStateException("Refresh token rotation chain is invalid");
            }
            if (!token.isRevoked()) {
                token.setRevoked(true);
                token.setRevokedAt(Instant.now());
                token.setRevokedReason(revocationReason);
                refreshTokenRepository.save(token);
            }

            String successorHash = token.getReplacedByHash();
            if (successorHash == null || successorHash.isBlank()) return true;
            token = refreshTokenRepository.findByTokenHashForUpdate(successorHash).orElse(null);
            if (token != null && !userId.equals(token.getUser().getId())) {
                throw new IllegalStateException("Refresh token rotation chain crossed account ownership");
            }
        }
        if (token != null) {
            throw new IllegalStateException("Refresh token rotation chain exceeded the safety limit");
        }
        return true;
    }

    @Transactional
    public void revokeAllUserTokensExceptSession(Long userId, Long sessionId, String reason) {
        if (userId == null || sessionId == null) {
            throw new UnauthorizedException("The current session could not be identified");
        }
        refreshTokenRepository.revokeAllByUserIdExceptSession(
                userId, sessionId, Instant.now(), reason != null ? reason : "USER_REVOKED_OTHER_SESSIONS");
    }

    @Transactional(readOnly = true)
    public boolean isAccessTokenSessionActive(io.jsonwebtoken.Claims claims) {
        if (claims == null) return false;
        Object rawSessionId = claims.get("sid");
        Object rawUserId = claims.get("userId");
        if (!(rawSessionId instanceof Number sessionId) || !(rawUserId instanceof Number userId)) return false;
        return refreshTokenRepository.existsByIdAndUserIdAndRevokedFalseAndExpiresAtAfter(
                sessionId.longValue(), userId.longValue(), Instant.now());
    }

    public record IssuedRefreshCredential(String rawToken, Long sessionId) {}
}

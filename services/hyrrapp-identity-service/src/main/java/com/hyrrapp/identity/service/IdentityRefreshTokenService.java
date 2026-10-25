package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.identity.dto.AuthResponse;
import com.hyrrapp.identity.dto.UserResponse;
import com.hyrrapp.identity.entity.IdentityRefreshToken;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.repository.IdentityRefreshTokenRepository;
import com.hyrrapp.identity.security.IdentityJwtTokenProvider;
import com.hyrrapp.identity.security.IdentityUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdentityRefreshTokenService {

    private final IdentityRefreshTokenRepository refreshTokenRepository;
    private final IdentityJwtTokenProvider tokenProvider;

    @Value("${hyrrapp.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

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
        String rawToken = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        String tokenHash = hashToken(rawToken);

        String ip = request != null ? request.getRemoteAddr() : "127.0.0.1";
        String userAgent = request != null ? request.getHeader("User-Agent") : "unknown";

        IdentityRefreshToken refreshToken = IdentityRefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .revoked(false)
                .createdByIp(ip)
                .userAgent(userAgent != null && userAgent.length() > 500 ? userAgent.substring(0, 500) : userAgent)
                .build();

        refreshTokenRepository.save(refreshToken);
        log.info("Created refresh token for user {}", user.getEmail());
        return rawToken;
    }

    @Transactional
    public AuthResponse rotateRefreshToken(String rawRefreshToken, HttpServletRequest request) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BadRequestException("Refresh token is required");
        }

        String tokenHash = hashToken(rawRefreshToken.trim());
        IdentityRefreshToken token = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (token.isRevoked()) {
            // Replay attack detection: revoke all tokens for this user!
            log.warn("Refresh token replay detected for user {}: token was previously revoked!", token.getUser().getEmail());
            refreshTokenRepository.revokeAllByUserId(token.getUser().getId(), Instant.now(), "REPLAY_ATTACK_DETECTED");
            throw new UnauthorizedException("Invalid refresh token: possible replay attack");
        }

        if (token.isExpired()) {
            token.setRevoked(true);
            token.setRevokedAt(Instant.now());
            token.setRevokedReason("TOKEN_EXPIRED");
            refreshTokenRepository.save(token);
            throw new UnauthorizedException("Refresh token has expired");
        }

        IdentityUser user = token.getUser();
        if (!user.isEnabled()) {
            throw new UnauthorizedException("User account is disabled");
        }

        // Issue successor token
        String newRawToken = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        String newTokenHash = hashToken(newRawToken);

        String ip = request != null ? request.getRemoteAddr() : "127.0.0.1";
        String userAgent = request != null ? request.getHeader("User-Agent") : "unknown";

        IdentityRefreshToken successorToken = IdentityRefreshToken.builder()
                .user(user)
                .tokenHash(newTokenHash)
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .revoked(false)
                .createdByIp(ip)
                .userAgent(userAgent != null && userAgent.length() > 500 ? userAgent.substring(0, 500) : userAgent)
                .build();

        refreshTokenRepository.save(successorToken);

        // Mark old token revoked and chained
        token.setRevoked(true);
        token.setRevokedAt(Instant.now());
        token.setRevokedReason("ROTATED");
        token.setReplacedByHash(newTokenHash);
        refreshTokenRepository.save(token);

        // Generate new JWT
        IdentityUserPrincipal principal = IdentityUserPrincipal.create(user);
        String newAccessToken = tokenProvider.generateTokenFromUserDetails(principal);

        return AuthResponse.of(
                newAccessToken,
                newRawToken,
                tokenProvider.getExpirationMs(),
                UserResponse.fromEntity(user)
        );
    }

    @Transactional
    public void revokeAllUserTokens(Long userId, String reason) {
        if (userId != null) {
            refreshTokenRepository.revokeAllByUserId(userId, Instant.now(), reason != null ? reason : "USER_REVOKED");
            log.info("Revoked all refresh tokens for user ID {}", userId);
        }
    }
}

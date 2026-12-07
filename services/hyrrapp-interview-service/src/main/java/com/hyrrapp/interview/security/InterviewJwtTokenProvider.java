package com.hyrrapp.interview.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Component
public class InterviewJwtTokenProvider {
    private static final long MAX_USER_TOKEN_LIFETIME_MS = 15 * 60 * 1000L;

    private final SecretKey key;
    private final String issuer;
    private final String audience;

    public InterviewJwtTokenProvider(
            @Value("${hyrrapp.jwt.secret}") String secret,
            @Value("${hyrrapp.jwt.issuer:hyrrapp}") String issuer,
            @Value("${hyrrapp.jwt.audience:hyrrapp-api}") String audience
    ) {
        if (secret == null || secret.isBlank() || issuer == null || issuer.isBlank()
                || audience == null || audience.isBlank()) {
            throw new IllegalStateException("JWT secret, issuer, and audience must be configured");
        }
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(secret);
        } catch (RuntimeException invalidBase64) {
            keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        }
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT signing key must contain at least 256 bits of key material");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.issuer = issuer;
        this.audience = audience;
    }

    public boolean validateToken(String token) {
        try {
            var jws = Jwts.parser().verifyWith(key).requireIssuer(issuer).requireAudience(audience)
                    .build().parseSignedClaims(token);
            Claims claims = jws.getPayload();
            String algorithm = jws.getHeader().getAlgorithm();
            Date issuedAt = claims.getIssuedAt();
            Date expiresAt = claims.getExpiration();
            return algorithm != null && Set.of("HS256", "HS384", "HS512").contains(algorithm.toUpperCase(Locale.ROOT))
                    && "USER".equals(claims.get("typ", String.class))
                    && isUuid(claims.getId())
                    && claims.getSubject() != null && !claims.getSubject().isBlank()
                    && claims.get("userId") instanceof Number userId && userId.longValue() > 0
                    && claims.get("credentialVersion") instanceof Number version && version.longValue() >= 0
                    && claims.get("role", String.class) != null && !claims.get("role", String.class).isBlank()
                    && issuedAt != null && expiresAt != null && expiresAt.after(issuedAt)
                    && expiresAt.getTime() - issuedAt.getTime() <= MAX_USER_TOKEN_LIFETIME_MS;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Invalid JWT token received in Interview Service ({})", e.getClass().getSimpleName());
            return false;
        }
    }

    public Claims getClaims(String token) {
        if (!validateToken(token)) {
            throw new IllegalArgumentException("Invalid interview user token");
        }
        return Jwts.parser().verifyWith(key).requireIssuer(issuer).requireAudience(audience)
                .build().parseSignedClaims(token).getPayload();
    }

    public Long getUserId(String token) {
        Claims claims = getClaims(token);
        Object userIdObj = claims.get("userId");
        if (userIdObj instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    public String getRole(String token) {
        Claims claims = getClaims(token);
        return claims.get("role", String.class);
    }

    public String getEmail(String token) {
        return getClaims(token).getSubject();
    }

    public Long getCompanyId(String token) {
        Claims claims = getClaims(token);
        Object compObj = claims.get("companyId");
        if (compObj instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    public Long getWorkspaceId(String token) {
        Claims claims = getClaims(token);
        Object wsObj = claims.get("workspaceId");
        if (wsObj instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    public String generateToken(Long userId, String email, String role, Long companyId, Long workspaceId) {
        if (userId == null || userId <= 0 || email == null || email.isBlank()
                || role == null || role.isBlank()) {
            throw new IllegalArgumentException("A valid user identity and role are required");
        }
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + MAX_USER_TOKEN_LIFETIME_MS);

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(email)
                .issuer(issuer)
                .audience().add(audience).and()
                .issuedAt(now)
                .expiration(expiryDate)
                .claims(Map.of(
                        "typ", "USER",
                        "userId", userId,
                        "credentialVersion", 0L,
                        "role", role,
                        "companyId", companyId != null ? companyId : 0L,
                        "workspaceId", workspaceId != null ? workspaceId : 0L
                ))
                .signWith(key)
                .compact();
    }

    private boolean isUuid(String value) {
        try {
            return value != null && UUID.fromString(value) != null;
        } catch (IllegalArgumentException invalidUuid) {
            return false;
        }
    }
}

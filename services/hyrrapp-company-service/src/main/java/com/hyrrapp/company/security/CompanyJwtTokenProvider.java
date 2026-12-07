package com.hyrrapp.company.security;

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
import java.util.UUID;

@Slf4j
@Component
public class CompanyJwtTokenProvider {

    private static final long MAX_ACCESS_TOKEN_LIFETIME_MS = 15 * 60 * 1000L;
    private static final String USER_TOKEN_TYPE = "USER";

    private final SecretKey key;
    private final String issuer;
    private final String audience;
    private final long clockSkewSeconds;

    public CompanyJwtTokenProvider(
            @Value("${hyrrapp.jwt.secret:${JWT_SECRET:}}") String secret,
            @Value("${hyrrapp.jwt.issuer:hyrrapp}") String issuer,
            @Value("${hyrrapp.jwt.audience:hyrrapp-api}") String audience,
            @Value("${hyrrapp.jwt.clock-skew-seconds:30}") long clockSkewSeconds
    ) {
        byte[] keyBytes = decodeKey(secret);
        if (keyBytes.length < 32 || issuer == null || issuer.isBlank() || audience == null || audience.isBlank()
                || clockSkewSeconds < 0 || clockSkewSeconds > 60) {
            throw new IllegalStateException("A valid JWT signing configuration must be configured");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.issuer = issuer;
        this.audience = audience;
        this.clockSkewSeconds = clockSkewSeconds;
    }

    public boolean validateToken(String token) {
        try {
            Claims claims = parseClaims(token);
            return USER_TOKEN_TYPE.equals(claims.get("typ", String.class))
                    && isUuid(claims.getId())
                    && claims.getSubject() != null && !claims.getSubject().isBlank()
                    && claims.get("userId") instanceof Number
                    && claims.get("credentialVersion") instanceof Number
                    && claims.get("role", String.class) != null && !claims.get("role", String.class).isBlank()
                    && lifetimeWithinMaximum(claims);
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Invalid JWT token received in Company Service: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    public Claims getClaims(String token) {
        return parseClaims(token);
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

    private Claims parseClaims(String token) {
        return Jwts.parser().verifyWith(key).clockSkewSeconds(clockSkewSeconds)
                .requireIssuer(issuer).requireAudience(audience).build().parseSignedClaims(token).getPayload();
    }

    private byte[] decodeKey(String secret) {
        if (secret == null || secret.isBlank()) {
            return new byte[0];
        }
        try {
            return Decoders.BASE64.decode(secret);
        } catch (RuntimeException notBase64) {
            return secret.getBytes(StandardCharsets.UTF_8);
        }
    }

    private boolean isUuid(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException invalidUuid) {
            return false;
        }
    }

    private boolean lifetimeWithinMaximum(Claims claims) {
        Date issuedAt = claims.getIssuedAt();
        Date expiresAt = claims.getExpiration();
        return issuedAt != null && expiresAt != null && expiresAt.after(issuedAt)
                && expiresAt.getTime() - issuedAt.getTime() <= MAX_ACCESS_TOKEN_LIFETIME_MS;
    }
}

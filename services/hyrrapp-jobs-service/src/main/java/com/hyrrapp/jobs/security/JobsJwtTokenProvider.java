package com.hyrrapp.jobs.security;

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
public class JobsJwtTokenProvider {

    private static final long MAX_ACCESS_TOKEN_LIFETIME_MS = 15 * 60 * 1000L;
    private static final String USER_TOKEN_TYPE = "USER";

    private final SecretKey key;
    private final String issuer;
    private final String audience;
    private final long clockSkewSeconds;

    public JobsJwtTokenProvider(
            @Value("${hyrrapp.jwt.secret:${JWT_SECRET:}}") String secret,
            @Value("${hyrrapp.jwt.issuer:hyrrapp}") String issuer,
            @Value("${hyrrapp.jwt.audience:hyrrapp-api}") String audience,
            @Value("${hyrrapp.jwt.clock-skew-seconds:30}") long clockSkewSeconds
    ) {
        byte[] keyBytes = decodeKey(secret);
        if (keyBytes.length < 32 || issuer == null || issuer.isBlank() || audience == null || audience.isBlank()
                || clockSkewSeconds < 0 || clockSkewSeconds > 60) {
            throw new IllegalStateException("A JWT signing secret of at least 32 bytes must be configured");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.issuer = issuer;
        this.audience = audience;
        this.clockSkewSeconds = clockSkewSeconds;
    }

    public boolean validateToken(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).clockSkewSeconds(clockSkewSeconds)
                    .requireIssuer(issuer).requireAudience(audience).build().parseSignedClaims(token).getPayload();
            return USER_TOKEN_TYPE.equals(claims.get("typ", String.class))
                    && isUuid(claims.getId())
                    && claims.getSubject() != null && !claims.getSubject().isBlank()
                    && claims.get("userId") instanceof Number
                    && claims.get("credentialVersion") instanceof Number
                    && lifetimeWithinMaximum(claims);
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Invalid JWT token received in Jobs Service: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    public Claims getClaims(String token) {
        return Jwts.parser().verifyWith(key).clockSkewSeconds(clockSkewSeconds)
                .requireIssuer(issuer).requireAudience(audience).build().parseSignedClaims(token).getPayload();
    }

    public Long getUserId(String token) {
        Claims claims = getClaims(token);
        Object userIdObj = claims.get("userId");
        if (userIdObj instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    public String getEmail(String token) {
        Claims claims = getClaims(token);
        String email = claims.get("email", String.class);
        if (email != null) return email;
        return claims.getSubject();
    }

    public String getRole(String token) {
        Claims claims = getClaims(token);
        String role = claims.get("role", String.class);
        if (role != null) return role;
        Object rolesObj = claims.get("roles");
        if (rolesObj instanceof java.util.List<?> list && !list.isEmpty()) {
            return list.getFirst().toString();
        }
        return "USER";
    }

    public Long getCompanyId(String token) {
        Claims claims = getClaims(token);
        Object compObj = claims.get("companyId");
        if (compObj instanceof Number number) {
            return number.longValue();
        }
        if (compObj instanceof String str) {
            try {
                return Long.parseLong(str);
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private byte[] decodeKey(String secret) {
        if (secret == null || secret.isBlank()) return new byte[0];
        try {
            return Decoders.BASE64.decode(secret);
        } catch (RuntimeException notBase64) {
            return secret.getBytes(StandardCharsets.UTF_8);
        }
    }

    private boolean isUuid(String value) {
        try { UUID.fromString(value); return true; }
        catch (IllegalArgumentException invalidUuid) { return false; }
    }

    private boolean lifetimeWithinMaximum(Claims claims) {
        Date issuedAt = claims.getIssuedAt();
        Date expiresAt = claims.getExpiration();
        return issuedAt != null && expiresAt != null && expiresAt.after(issuedAt)
                && expiresAt.getTime() - issuedAt.getTime() <= MAX_ACCESS_TOKEN_LIFETIME_MS;
    }
}

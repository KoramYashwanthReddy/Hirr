package com.hyrrapp.billing.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Validates cryptographic JWT tokens and extracts authoritative user and tenant claims
 * within the Billing microservice.
 */
@Slf4j
@Component
public class BillingJwtTokenProvider {

    private final SecretKey signingKey;

    public BillingJwtTokenProvider(
            @Value("${hyrrapp.jwt.secret:404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970}") String secret
    ) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            byte[] padded = new byte[32];
            System.arraycopy(keyBytes, 0, padded, 0, keyBytes.length);
            this.signingKey = Keys.hmacShaKeyFor(padded);
        } else {
            this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        }
    }

    public boolean validateToken(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token);

            // Enforce explicit HMAC signing algorithm (reject 'none' or asymmetric key confusion)
            String alg = jws.getHeader().getAlgorithm();
            if (alg == null || !alg.toUpperCase(Locale.ROOT).startsWith("HS")) {
                log.warn("Billing service rejected JWT with unauthorized algorithm: [{}]", alg);
                return false;
            }

            Claims claims = jws.getPayload();
            if (claims.getSubject() == null || claims.getSubject().isBlank()) {
                log.warn("Billing service rejected JWT: missing subject claim");
                return false;
            }

            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Invalid JWT token received in Billing Service: {}", e.getMessage());
            return false;
        }
    }

    public Claims getClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Long getUserId(String token) {
        Claims claims = getClaims(token);
        Object userIdObj = claims.get("userId");
        if (userIdObj instanceof Number number) {
            return number.longValue();
        }
        if (userIdObj instanceof String str) {
            try {
                return Long.parseLong(str);
            } catch (NumberFormatException ignored) {}
        }
        String sub = claims.getSubject();
        if (sub != null) {
            try {
                return Long.parseLong(sub);
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    public String getEmail(String token) {
        Claims claims = getClaims(token);
        String email = claims.get("email", String.class);
        if (email != null && !email.isBlank()) {
            return email;
        }
        return claims.getSubject();
    }

    public String getRole(String token) {
        Claims claims = getClaims(token);
        String role = claims.get("role", String.class);
        if (role != null && !role.isBlank()) {
            return role;
        }
        Object rolesObj = claims.get("roles");
        if (rolesObj instanceof java.util.List<?> list && !list.isEmpty()) {
            return list.getFirst().toString();
        }
        return "USER";
    }

    public Long getCompanyId(String token) {
        Claims claims = getClaims(token);
        Object compObj = claims.get("companyId");
        if (compObj == null) {
            compObj = claims.get("tenantId");
        }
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
}

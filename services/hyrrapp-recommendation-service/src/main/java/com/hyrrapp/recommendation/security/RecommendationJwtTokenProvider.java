package com.hyrrapp.recommendation.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Slf4j
@Component
public class RecommendationJwtTokenProvider {

    private final SecretKey key;
    private final String issuer;

    public RecommendationJwtTokenProvider(
            @Value("${hyrrapp.security.jwt.secret:default-secret-key-that-is-at-least-32-bytes-long}") String secret,
            @Value("${hyrrapp.jwt.issuer:hyrrapp-identity-service}") String issuer
    ) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            byte[] padded = new byte[32];
            System.arraycopy(keyBytes, 0, padded, 0, keyBytes.length);
            this.key = Keys.hmacShaKeyFor(padded);
        } else {
            this.key = Keys.hmacShaKeyFor(keyBytes);
        }
        this.issuer = issuer;
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Invalid JWT token received in Recommendation Service: {}", e.getMessage());
            return false;
        }
    }

    public Claims getClaims(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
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
            } catch (NumberFormatException ignored) {
            }
        }
        String sub = claims.getSubject();
        if (sub != null) {
            try {
                return Long.parseLong(sub);
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    public String getEmail(String token) {
        Claims claims = getClaims(token);
        String email = claims.get("email", String.class);
        if (email == null) {
            email = claims.getSubject();
        }
        return email;
    }

    public String getRole(String token) {
        Claims claims = getClaims(token);
        String role = claims.get("role", String.class);
        if (role == null) {
            role = "USER";
        }
        if (role.startsWith("ROLE_")) {
            role = role.substring(5);
        }
        return role;
    }

    public Long getCompanyId(String token) {
        Claims claims = getClaims(token);
        Object companyIdObj = claims.get("companyId");
        if (companyIdObj instanceof Number number) {
            return number.longValue();
        }
        if (companyIdObj instanceof String str) {
            try {
                return Long.parseLong(str);
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}

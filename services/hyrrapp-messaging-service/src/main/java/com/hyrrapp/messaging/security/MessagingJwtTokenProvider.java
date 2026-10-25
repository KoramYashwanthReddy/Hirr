package com.hyrrapp.messaging.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

@Slf4j
@Component
public class MessagingJwtTokenProvider {

    private final SecretKey key;
    private final String issuer;

    public MessagingJwtTokenProvider(
            @Value("${hyrrapp.jwt.secret}") String secret,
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
            log.warn("Invalid JWT token received in Messaging Service: {}", e.getMessage());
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
        return null;
    }

    public String getEmail(String token) {
        Claims claims = getClaims(token);
        return claims.getSubject();
    }

    public String getRole(String token) {
        Claims claims = getClaims(token);
        return claims.get("role", String.class);
    }

    public Long getCompanyId(String token) {
        Claims claims = getClaims(token);
        Object companyIdObj = claims.get("companyId");
        if (companyIdObj instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    public String generateToken(Long userId, String email, String role, Long companyId) {
        long validityInMs = 3600000;
        Date now = new Date();
        Date validity = new Date(now.getTime() + validityInMs);

        return Jwts.builder()
                .subject(email)
                .issuer(issuer)
                .claims(Map.of(
                        "userId", userId,
                        "role", role != null ? role : "CANDIDATE",
                        "companyId", companyId != null ? companyId : 0L
                ))
                .issuedAt(now)
                .expiration(validity)
                .signWith(key)
                .compact();
    }
}

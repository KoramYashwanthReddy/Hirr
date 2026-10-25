package com.hyrrapp.interview.security;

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
public class InterviewJwtTokenProvider {

    private final SecretKey key;
    private final String issuer;

    public InterviewJwtTokenProvider(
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
            log.warn("Invalid JWT token received in Interview Service: {}", e.getMessage());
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
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + 86400000); // 24 hours

        return Jwts.builder()
                .subject(email)
                .issuer(issuer)
                .issuedAt(now)
                .expiration(expiryDate)
                .claims(Map.of(
                        "userId", userId,
                        "role", role,
                        "companyId", companyId != null ? companyId : 0L,
                        "workspaceId", workspaceId != null ? workspaceId : 0L
                ))
                .signWith(key)
                .compact();
    }
}

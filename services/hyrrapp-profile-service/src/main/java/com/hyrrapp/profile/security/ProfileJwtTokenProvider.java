package com.hyrrapp.profile.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SecurityException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Component
public class ProfileJwtTokenProvider {

    @Value("${hyrrapp.jwt.secret:c3VwZXItc2VjdXJlLWVudGVycHJpc2Utand0LXNpZ25pbmcta2V5LWZvci1oaXJyYXBwLTIwMjY=}")
    private String jwtSecret;

    private SecretKey signingKey;

    @PostConstruct
    public void init() {
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(jwtSecret);
        } catch (RuntimeException e) {
            keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        }
        if (keyBytes.length < 32) {
            throw new IllegalStateException("hyrrapp.jwt.secret must contain at least 256 bits of key material");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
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

            String alg = jws.getHeader().getAlgorithm();
            if (alg == null || !alg.toUpperCase(Locale.ROOT).startsWith("HS")) {
                log.warn("JWT rejected: unauthorized algorithm [{}]", alg);
                return false;
            }

            if (jws.getPayload().getSubject() == null || jws.getPayload().getSubject().isBlank()) {
                log.warn("JWT rejected: missing subject claim");
                return false;
            }

            return true;
        } catch (SecurityException | MalformedJwtException e) {
            log.warn("JWT signature validation failed: {}", e.getClass().getSimpleName());
        } catch (ExpiredJwtException e) {
            log.debug("JWT validation failed: token expired");
        } catch (UnsupportedJwtException e) {
            log.warn("JWT validation failed: unsupported token");
        } catch (IllegalArgumentException e) {
            log.warn("JWT validation failed: empty or invalid token");
        } catch (JwtException e) {
            log.warn("JWT validation failed: {}", e.getClass().getSimpleName());
        }
        return false;
    }

    public ProfilePrincipal extractPrincipal(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String username = claims.getSubject();
        Number userIdNum = claims.get("userId", Number.class);
        Long userId = userIdNum != null ? userIdNum.longValue() : null;

        List<String> roles = new ArrayList<>();
        String roleStr = claims.get("role", String.class);
        if (roleStr != null && !roleStr.isBlank()) {
            roles.add(roleStr);
        }
        Object rolesObj = claims.get("roles");
        if (rolesObj instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    roles.add(item.toString());
                }
            }
        }

        return ProfilePrincipal.builder()
                .userId(userId)
                .username(username)
                .email(username)
                .roles(roles)
                .build();
    }
}

package com.hyrrapp.identity.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SecurityException;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Locale;

@Slf4j
@Component
public class IdentityJwtTokenProvider {

    @Value("${hyrrapp.jwt.secret:c3VwZXItc2VjdXJlLWVudGVycHJpc2Utand0LXNpZ25pbmcta2V5LWZvci1oaXJyYXBwLTIwMjY=}")
    private String jwtSecret;

    @Getter
    @Value("${hyrrapp.jwt.expiration-ms:86400000}")
    private long expirationMs;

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

    public String generateToken(Authentication authentication) {
        IdentityUserPrincipal userPrincipal = (IdentityUserPrincipal) authentication.getPrincipal();
        return generateTokenFromUserDetails(userPrincipal);
    }

    public String generateTokenFromUserDetails(IdentityUserPrincipal userPrincipal) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(userPrincipal.getUsername())
                .claim("userId", userPrincipal.getId())
                .claim("role", userPrincipal.getRole() != null ? userPrincipal.getRole().name() : null)
                .claim("firstName", userPrincipal.getFirstName())
                .claim("lastName", userPrincipal.getLastName())
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(signingKey)
                .compact();
    }

    public String getUsernameFromToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("JWT token cannot be null or blank");
        }
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        return claims.getSubject();
    }

    public Claims getClaimsFromToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("JWT token cannot be null or blank");
        }
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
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

            // Enforce explicit HMAC signing algorithm (reject 'none' or asymmetric algorithm confusion)
            String alg = jws.getHeader().getAlgorithm();
            if (alg == null || !alg.toUpperCase(Locale.ROOT).startsWith("HS")) {
                log.warn("JWT rejected: unauthorized algorithm [{}]", alg);
                return false;
            }

            // Enforce subject presence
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

    public long getRemainingLifetimeMs(String token) {
        Claims claims = Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token).getPayload();
        Date expiresAt = claims.getExpiration();
        return expiresAt == null ? 0 : Math.max(0, expiresAt.getTime() - System.currentTimeMillis());
    }
}

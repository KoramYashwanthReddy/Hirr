package com.hyrrapp.modules.auth.security;

import com.hyrrapp.config.JwtProperties;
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
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
public class JwtTokenProvider {

    @Value("${hyrrapp.jwt.secret}")
    private String jwtSecret;

    @Getter
    @Value("${hyrrapp.jwt.expiration-ms:86400000}")
    private long expirationMs;

    @Getter
    @Setter
    @Autowired(required = false)
    private JwtProperties jwtProperties = new JwtProperties();

    private SecretKey signingKey;

    public static final String CLAIM_TOKEN_TYPE = "typ";
    public static final String TOKEN_TYPE_USER = "USER";
    public static final String TOKEN_TYPE_SERVICE = "SERVICE";
    public static final String CLAIM_SCOPES = "scopes";
    public static final String CLAIM_ROLES = "roles";

    @PostConstruct
    public void init() {
        if (jwtProperties == null) {
            jwtProperties = new JwtProperties();
        }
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
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        return generateTokenFromUserDetails(userPrincipal);
    }

    public String generateTokenFromUserDetails(UserPrincipal userPrincipal) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        String issuer = (jwtProperties != null && jwtProperties.getIssuer() != null)
                ? jwtProperties.getIssuer() : "hyrrapp";
        String audience = (jwtProperties != null && jwtProperties.getAudience() != null)
                ? jwtProperties.getAudience() : "hyrrapp-api";

        return Jwts.builder()
                .subject(userPrincipal.getUsername())
                .issuer(issuer)
                .audience().add(audience).and()
                .claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_USER)
                .claim("userId", userPrincipal.getId())
                .claim("role", userPrincipal.getRole() != null ? userPrincipal.getRole().name() : null)
                .claim("firstName", userPrincipal.getFirstName())
                .claim("lastName", userPrincipal.getLastName())
                .issuedAt(now)
                .notBefore(now)
                .expiration(expiryDate)
                .signWith(signingKey)
                .compact();
    }

    /**
     * Generates a signed, audience-restricted JWT service token for inter-service communication (Module 32).
     */
    public String generateServiceToken(String callerService, String targetAudience, List<String> scopes, long lifetimeMs) {
        Date now = new Date();
        long validityMs = lifetimeMs > 0 ? lifetimeMs : 300_000L; // default 5 minutes
        Date expiryDate = new Date(now.getTime() + validityMs);

        String issuer = (jwtProperties != null && jwtProperties.getServiceIssuer() != null)
                ? jwtProperties.getServiceIssuer() : "hyrrapp-service";
        String aud = (targetAudience != null && !targetAudience.isBlank())
                ? targetAudience
                : ((jwtProperties != null && jwtProperties.getServiceAudience() != null)
                    ? jwtProperties.getServiceAudience() : "hyrrapp-internal");

        return Jwts.builder()
                .subject(callerService)
                .issuer(issuer)
                .audience().add(aud).and()
                .claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_SERVICE)
                .claim(CLAIM_SCOPES, scopes != null ? scopes : List.of())
                .claim(CLAIM_ROLES, List.of("ROLE_INTERNAL_SERVICE"))
                .issuedAt(now)
                .notBefore(now)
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

    /**
     * Validates cryptographic properties and claims of a JWT token.
     */
    public boolean validateToken(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token);

            // Enforce explicit HMAC signing algorithm (reject 'none' or asymmetric confusion)
            String alg = jws.getHeader().getAlgorithm();
            if (alg == null || !alg.toUpperCase(java.util.Locale.ROOT).startsWith("HS")) {
                log.warn("JWT rejected: unauthorized algorithm [{}]", alg);
                return false;
            }

            // Enforce subject presence
            Claims claims = jws.getPayload();
            if (claims.getSubject() == null || claims.getSubject().isBlank()) {
                log.warn("JWT rejected: missing subject claim");
                return false;
            }

            // Enforce not-before time validation if present
            Date notBefore = claims.getNotBefore();
            if (notBefore != null) {
                long skewMs = (jwtProperties != null ? jwtProperties.getClockSkewSeconds() : 30L) * 1000L;
                if (new Date(System.currentTimeMillis() + skewMs).before(notBefore)) {
                    log.warn("JWT rejected: token is not yet valid (notBefore={})", notBefore);
                    return false;
                }
            }

            // Enforce issuer validation if required
            if (jwtProperties != null && jwtProperties.isRequireIssuerValidation()) {
                String tokenIssuer = claims.getIssuer();
                if (tokenIssuer == null || (!tokenIssuer.equals(jwtProperties.getIssuer()) && !tokenIssuer.equals(jwtProperties.getServiceIssuer()))) {
                    log.warn("JWT rejected: issuer mismatch [tokenIssuer={}, expected={}]", tokenIssuer, jwtProperties.getIssuer());
                    return false;
                }
            }

            // Enforce audience validation if required
            if (jwtProperties != null && jwtProperties.isRequireAudienceValidation()) {
                Set<String> tokenAudience = claims.getAudience();
                if (tokenAudience == null || (!tokenAudience.contains(jwtProperties.getAudience()) && !tokenAudience.contains(jwtProperties.getServiceAudience()))) {
                    log.warn("JWT rejected: audience mismatch [tokenAudience={}, expected={}]", tokenAudience, jwtProperties.getAudience());
                    return false;
                }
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

    /**
     * Validates that a token is a valid USER token and not a service token.
     */
    public boolean validateUserToken(String token) {
        if (!validateToken(token)) {
            return false;
        }
        try {
            Claims claims = getClaimsFromToken(token);
            String typ = claims.get(CLAIM_TOKEN_TYPE, String.class);
            if (TOKEN_TYPE_SERVICE.equalsIgnoreCase(typ)) {
                log.warn("User authentication rejected: Service token presented on user endpoint for subject [{}]", claims.getSubject());
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Validates that a token is a valid SERVICE token intended for the given audience.
     */
    public boolean validateServiceToken(String token, String expectedAudience) {
        if (!validateToken(token)) {
            return false;
        }
        try {
            Claims claims = getClaimsFromToken(token);
            String typ = claims.get(CLAIM_TOKEN_TYPE, String.class);
            if (!TOKEN_TYPE_SERVICE.equalsIgnoreCase(typ)) {
                log.warn("Service authentication rejected: Non-service token (typ={}) presented on service endpoint", typ);
                return false;
            }

            if (expectedAudience != null && !expectedAudience.isBlank()) {
                Set<String> aud = claims.getAudience();
                if (aud == null || (!aud.contains(expectedAudience) && !aud.contains("hyrrapp-internal") && !aud.contains("all-services"))) {
                    log.warn("Service token audience mismatch: token aud={}, expected={}", aud, expectedAudience);
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            log.warn("Service token validation error: {}", e.getMessage());
            return false;
        }
    }

    public boolean isServiceToken(String token) {
        try {
            Claims claims = getClaimsFromToken(token);
            return TOKEN_TYPE_SERVICE.equalsIgnoreCase(claims.get(CLAIM_TOKEN_TYPE, String.class));
        } catch (Exception e) {
            return false;
        }
    }

    public long getRemainingLifetimeMs(String token) {
        Claims claims = Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token).getPayload();
        Date expiresAt = claims.getExpiration();
        return expiresAt == null ? 0 : Math.max(0, expiresAt.getTime() - System.currentTimeMillis());
    }
}
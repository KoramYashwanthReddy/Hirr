package com.hyrrapp.gateway;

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

/**
 * Production-grade JWT validation component at the API Gateway perimeter.
 * Validates cryptographic HMAC signature, enforces allowed signing algorithms (HS256/384/512),
 * verifies expiration and subject claims, and extracts authoritative user context.
 */
@Slf4j
@Component
public class GatewayJwtValidator {

    @Value("${hyrrapp.jwt.secret:${JWT_SECRET:your_jwt_secret_key_minimum_256_bits_for_hmac_sha_test}}")
    private String jwtSecret;

    @Value("${hyrrapp.jwt.clock-skew-seconds:60}")
    private long clockSkewSeconds;

    @Value("${hyrrapp.jwt.issuer:}")
    private String expectedIssuer;

    @Value("${hyrrapp.jwt.audience:}")
    private String expectedAudience;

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
        log.info("Initialized GatewayJwtValidator with HMAC-SHA key (minimum 256 bits verified)");
    }

    /**
     * Extracts the raw token from an Authorization header ("Bearer <token>").
     */
    public String extractBearerToken(String authHeader) {
        if (authHeader == null || authHeader.isBlank()) {
            return null;
        }
        String trimmed = authHeader.trim();
        if (trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = trimmed.substring(7).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }

    /**
     * Validates cryptographic signature, expiration, algorithm, and mandatory claims.
     */
    public GatewayJwtValidationResult validateToken(String token) {
        if (token == null || token.isBlank()) {
            return GatewayJwtValidationResult.invalid("MISSING_TOKEN", "JWT token is missing or empty");
        }

        try {
            var parserBuilder = Jwts.parser()
                    .verifyWith(signingKey)
                    .clockSkewSeconds(clockSkewSeconds);

            if (expectedIssuer != null && !expectedIssuer.isBlank()) {
                parserBuilder.requireIssuer(expectedIssuer);
            }
            if (expectedAudience != null && !expectedAudience.isBlank()) {
                parserBuilder.requireAudience(expectedAudience);
            }

            Jws<Claims> jws = parserBuilder
                    .build()
                    .parseSignedClaims(token);

            // 1. Enforce strict HMAC signing algorithm (reject 'none' or asymmetric algorithm confusion)
            String alg = jws.getHeader().getAlgorithm();
            if (alg == null || !alg.toUpperCase(Locale.ROOT).startsWith("HS")) {
                log.warn("Gateway rejected JWT with unauthorized algorithm: [{}]", alg);
                return GatewayJwtValidationResult.invalid("UNAUTHORIZED_ALGORITHM", "JWT signing algorithm is not permitted: " + alg);
            }

            Claims claims = jws.getPayload();

            // 2. Enforce subject presence
            String subject = claims.getSubject();
            if (subject == null || subject.isBlank()) {
                log.warn("Gateway rejected JWT with missing or blank subject claim");
                return GatewayJwtValidationResult.invalid("MISSING_SUBJECT", "JWT subject claim is required");
            }

            // 3. Extract authoritative claims
            Long userId = null;
            Object userIdObj = claims.get("userId");
            if (userIdObj instanceof Number num) {
                userId = num.longValue();
            } else if (userIdObj instanceof String str && !str.isBlank()) {
                try {
                    userId = Long.parseLong(str);
                } catch (NumberFormatException ignored) {
                }
            }

            String role = claims.get("role", String.class);
            List<String> rolesList = new ArrayList<>();
            if (role != null && !role.isBlank()) {
                rolesList.add(role);
            }

            Object rolesObj = claims.get("roles");
            if (rolesObj instanceof List<?> list) {
                for (Object item : list) {
                    if (item != null) {
                        rolesList.add(item.toString());
                    }
                }
            }

            String tenantId = null;
            Object tenantObj = claims.get("tenantId");
            if (tenantObj != null) {
                tenantId = tenantObj.toString();
            }

            String firstName = claims.get("firstName", String.class);
            String lastName = claims.get("lastName", String.class);

            GatewayUserPrincipal principal = GatewayUserPrincipal.builder()
                    .userId(userId)
                    .username(subject)
                    .role(role)
                    .roles(rolesList)
                    .tenantId(tenantId)
                    .firstName(firstName)
                    .lastName(lastName)
                    .build();

            return GatewayJwtValidationResult.valid(principal);

        } catch (ExpiredJwtException e) {
            log.debug("Gateway JWT validation failed: token expired");
            return GatewayJwtValidationResult.invalid("TOKEN_EXPIRED", "JWT token has expired");
        } catch (PrematureJwtException e) {
            log.warn("Gateway rejected JWT token that is not yet valid (premature)");
            return GatewayJwtValidationResult.invalid("TOKEN_NOT_YET_VALID", "JWT token is not yet valid (nbf constraint)");
        } catch (IncorrectClaimException e) {
            log.warn("Gateway rejected JWT with incorrect claim: {}", e.getMessage());
            return GatewayJwtValidationResult.invalid("INVALID_CLAIM", "JWT claim validation failed: " + e.getMessage());
        } catch (MissingClaimException e) {
            log.warn("Gateway rejected JWT with missing required claim: {}", e.getMessage());
            return GatewayJwtValidationResult.invalid("MISSING_CLAIM", "JWT missing required claim: " + e.getMessage());
        } catch (SecurityException e) {
            log.warn("Gateway JWT signature verification failed");
            return GatewayJwtValidationResult.invalid("INVALID_SIGNATURE", "JWT signature verification failed");
        } catch (MalformedJwtException e) {
            log.warn("Gateway rejected malformed JWT token");
            return GatewayJwtValidationResult.invalid("MALFORMED_TOKEN", "JWT token structure is malformed");
        } catch (UnsupportedJwtException e) {
            log.warn("Gateway rejected unsupported JWT token");
            return GatewayJwtValidationResult.invalid("UNSUPPORTED_TOKEN", "JWT token type is unsupported");
        } catch (IllegalArgumentException e) {
            log.warn("Gateway rejected invalid JWT token argument");
            return GatewayJwtValidationResult.invalid("INVALID_TOKEN", "JWT token argument is invalid");
        } catch (JwtException e) {
            log.warn("Gateway JWT validation failed: {}", e.getClass().getSimpleName());
            return GatewayJwtValidationResult.invalid("INVALID_TOKEN", "JWT validation failed: " + e.getMessage());
        }
    }
}

package com.hyrrapp.modules.auth.security;

import com.hyrrapp.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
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
import java.util.UUID;

@Slf4j
@Component
public class JwtTokenProvider {

    private static final long MAX_ACCESS_TOKEN_LIFETIME_MS = 15 * 60 * 1000L;

    @Value("${hyrrapp.jwt.secret}")
    private String jwtSecret;

    @Getter
    @Value("${hyrrapp.jwt.expiration-ms:900000}")
    private long expirationMs = MAX_ACCESS_TOKEN_LIFETIME_MS;

    @Getter
    @Setter
    @Autowired(required = false)
    private JwtProperties jwtProperties = new JwtProperties();

    private SecretKey userSigningKey;
    private SecretKey serviceSigningKey;

    public static final String CLAIM_TOKEN_TYPE = "typ";
    public static final String TOKEN_TYPE_USER = "USER";
    public static final String TOKEN_TYPE_SERVICE = "SERVICE";
    public static final String CLAIM_SCOPES = "scopes";
    public static final String CLAIM_ROLES = "roles";

    @PostConstruct
    public void init() {
        if (expirationMs > MAX_ACCESS_TOKEN_LIFETIME_MS) {
            log.warn("Configured access-token lifetime exceeds the 15-minute security maximum; applying the maximum.");
            expirationMs = MAX_ACCESS_TOKEN_LIFETIME_MS;
        }
        if (jwtProperties == null) {
            jwtProperties = new JwtProperties();
        }
        byte[] userKeyBytes = keyBytes(jwtSecret, "hyrrapp.jwt.secret");
        String configuredServiceSecret = jwtProperties.getServiceSecret();
        boolean hasConfiguredSecret = configuredServiceSecret != null
                && !configuredServiceSecret.isBlank()
                && !configuredServiceSecret.startsWith("${");
        byte[] serviceKeyBytes = !hasConfiguredSecret
                ? deriveDevelopmentServiceKey(userKeyBytes)
                : keyBytes(configuredServiceSecret, "hyrrapp.jwt.service-secret");
        if (java.security.MessageDigest.isEqual(userKeyBytes, serviceKeyBytes)) {
            throw new IllegalStateException("User and service JWT signing keys must be distinct");
        }
        this.userSigningKey = Keys.hmacShaKeyFor(userKeyBytes);
        this.serviceSigningKey = Keys.hmacShaKeyFor(serviceKeyBytes);
    }

    private byte[] keyBytes(String secret, String propertyName) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(propertyName + " must contain at least 256 bits of key material");
        }
        byte[] bytes;
        try {
            bytes = Decoders.BASE64.decode(secret);
        } catch (RuntimeException e) {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
        }
        if (bytes.length < 32) {
            throw new IllegalStateException(propertyName + " must contain at least 256 bits of key material");
        }
        return bytes;
    }

    private byte[] deriveDevelopmentServiceKey(byte[] userKeyBytes) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(userKeyBytes, "HmacSHA256"));
            return mac.doFinal("hyrrapp-service-jwt-key-v1".getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException failure) {
            throw new IllegalStateException("Unable to initialize service JWT signing key", failure);
        }
    }

    public String generateToken(Authentication authentication) {
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        return generateTokenFromUserDetails(userPrincipal);
    }

    public String generateTokenFromUserDetails(UserPrincipal userPrincipal) {
        return generateTokenFromUserDetails(userPrincipal, null);
    }

    public String generateTokenFromUserDetails(UserPrincipal userPrincipal, String sessionId) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        String issuer = (jwtProperties != null && jwtProperties.getIssuer() != null)
                ? jwtProperties.getIssuer() : "hyrrapp";
        String audience = (jwtProperties != null && jwtProperties.getAudience() != null)
                ? jwtProperties.getAudience() : "hyrrapp-api";

        return Jwts.builder()
                // A unique identifier gives every access credential an auditable,
                // independently revocable identity. It is deliberately generated
                // server-side rather than derived from a user or session identifier.
                .id(UUID.randomUUID().toString())
                .subject(userPrincipal.getUsername())
                .issuer(issuer)
                .audience().add(audience).and()
                .claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_USER)
                .claim("userId", userPrincipal.getId())
                .claim("credentialVersion", userPrincipal.getCredentialVersion())
                .claim("sid", sessionId)
                .claim("role", userPrincipal.getRole() != null ? userPrincipal.getRole().name() : null)
                .claim("firstName", userPrincipal.getFirstName())
                .claim("lastName", userPrincipal.getLastName())
                .issuedAt(now)
                .notBefore(now)
                .expiration(expiryDate)
                .signWith(userSigningKey)
                .compact();
    }

    /**
     * Generates a signed, audience-restricted JWT service token for inter-service communication (Module 32).
     */
    public String generateServiceToken(String callerService, String targetAudience, List<String> scopes, long lifetimeMs) {
        Date now = new Date();
        long validityMs = lifetimeMs > 0 ? Math.min(lifetimeMs, 300_000L) : 300_000L;
        Date expiryDate = new Date(now.getTime() + validityMs);

        String issuer = (jwtProperties != null && jwtProperties.getServiceIssuer() != null)
                ? jwtProperties.getServiceIssuer() : "hyrrapp-service";
        String aud = (targetAudience != null && !targetAudience.isBlank())
                ? targetAudience
                : ((jwtProperties != null && jwtProperties.getServiceAudience() != null)
                    ? jwtProperties.getServiceAudience() : "hyrrapp-internal");

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(callerService)
                .issuer(issuer)
                .audience().add(aud).and()
                .claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_SERVICE)
                .claim(CLAIM_SCOPES, scopes != null ? scopes : List.of())
                .claim(CLAIM_ROLES, List.of("ROLE_INTERNAL_SERVICE"))
                .issuedAt(now)
                .notBefore(now)
                .expiration(expiryDate)
                .signWith(serviceSigningKey)
                .compact();
    }

    public String getUsernameFromToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("JWT token cannot be null or blank");
        }
        return parseWithEitherKey(token).getSubject();
    }

    public Claims getClaimsFromToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("JWT token cannot be null or blank");
        }
        return parseWithEitherKey(token);
    }

    private Claims parseWithEitherKey(String token) {
        try {
            return parseWithKey(token, userSigningKey);
        } catch (JwtException | IllegalArgumentException userKeyFailure) {
            return parseWithKey(token, serviceSigningKey);
        }
    }

    private Claims parseWithKey(String token, SecretKey key) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    private Claims validatedClaims(String token, SecretKey key) {
        if (token == null || token.isBlank()) return null;
        try {
            Jws<Claims> jws = Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
            String algorithm = jws.getHeader().getAlgorithm();
            Claims claims = jws.getPayload();
            if (algorithm == null || !Set.of("HS256", "HS384", "HS512")
                    .contains(algorithm.toUpperCase(java.util.Locale.ROOT))
                    || claims.getId() == null || !isUuid(claims.getId())
                    || claims.getSubject() == null || claims.getSubject().isBlank()
                    || claims.getIssuedAt() == null || claims.getExpiration() == null
                    || !claims.getExpiration().after(claims.getIssuedAt())) return null;
            return claims;
        } catch (JwtException | IllegalArgumentException failure) {
            return null;
        }
    }

    private boolean lifetimeWithin(Claims claims, long maximumLifetimeMs) {
        return claims.getExpiration().getTime() - claims.getIssuedAt().getTime() <= maximumLifetimeMs;
    }

    private boolean isUuid(String value) {
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException invalidUuid) {
            return false;
        }
    }

    /**
     * Validates cryptographic properties and claims of a JWT token.
     */
    public boolean validateToken(String token) {
        try {
            Claims userClaims = validatedClaims(token, userSigningKey);
            if (userClaims != null && TOKEN_TYPE_USER.equals(userClaims.get(CLAIM_TOKEN_TYPE, String.class))) {
                return validateUserToken(token);
            }
            Claims serviceClaims = validatedClaims(token, serviceSigningKey);
            String serviceIssuer = jwtProperties != null ? jwtProperties.getServiceIssuer() : null;
            return serviceClaims != null
                    && TOKEN_TYPE_SERVICE.equals(serviceClaims.get(CLAIM_TOKEN_TYPE, String.class))
                    && serviceIssuer != null && !serviceIssuer.isBlank()
                    && serviceIssuer.equals(serviceClaims.getIssuer())
                    && serviceClaims.getAudience() != null && !serviceClaims.getAudience().isEmpty()
                    && lifetimeWithin(serviceClaims, 300_000L);
        } catch (RuntimeException invalidClaims) {
            return false;
        }
    }

    /** Validates the full core-API user-token contract, including token purpose, issuer, and audience. */
    public boolean validateUserToken(String token) {
        try {
            Claims claims = validatedClaims(token, userSigningKey);
            if (claims == null) return false;
            String issuer = jwtProperties != null ? jwtProperties.getIssuer() : "hyrrapp";
            String audience = jwtProperties != null ? jwtProperties.getAudience() : "hyrrapp-api";
            Set<String> audiences = claims.getAudience();
            boolean valid = TOKEN_TYPE_USER.equals(claims.get(CLAIM_TOKEN_TYPE, String.class))
                    && issuer != null && !issuer.isBlank() && issuer.equals(claims.getIssuer())
                    && audience != null && !audience.isBlank() && audiences != null && audiences.contains(audience)
                    && claims.get("userId") instanceof Number
                    && claims.get("credentialVersion") instanceof Number
                    && lifetimeWithin(claims, MAX_ACCESS_TOKEN_LIFETIME_MS);
            if (!valid) log.warn("User authentication rejected: token purpose, issuer, audience, or required claims are invalid");
            return valid;
        } catch (RuntimeException invalidClaims) {
            return false;
        }
    }

    /**
     * Validates that a token is a valid SERVICE token intended for the given audience.
     */
    public boolean validateServiceToken(String token, String expectedAudience) {
        try {
            Claims claims = validatedClaims(token, serviceSigningKey);
            if (claims == null) return false;
            String issuer = jwtProperties != null ? jwtProperties.getServiceIssuer() : "hyrrapp-service";
            String audience = expectedAudience != null && !expectedAudience.isBlank()
                    ? expectedAudience
                    : (jwtProperties != null ? jwtProperties.getServiceAudience() : "hyrrapp-internal");
            Set<String> audiences = claims.getAudience();
            boolean valid = TOKEN_TYPE_SERVICE.equals(claims.get(CLAIM_TOKEN_TYPE, String.class))
                    && issuer != null && !issuer.isBlank() && issuer.equals(claims.getIssuer())
                    && audience != null && !audience.isBlank() && audiences != null && audiences.contains(audience)
                    && lifetimeWithin(claims, 300_000L);
            if (!valid) log.warn("Service authentication rejected: token purpose, issuer, or audience is invalid");
            return valid;
        } catch (RuntimeException invalidClaims) {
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
        Claims claims = parseWithEitherKey(token);
        Date expiresAt = claims.getExpiration();
        return expiresAt == null ? 0 : Math.max(0, expiresAt.getTime() - System.currentTimeMillis());
    }
}

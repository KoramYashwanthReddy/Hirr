package com.hyrrapp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Enterprise typed configuration properties for JWT token issuance, validation, and lifetime.
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.jwt")
public class JwtProperties {

    /**
     * Secret key used for signing and verifying JWT tokens (minimum 256 bits).
     */
    private String secret;

    /**
     * Access token validity period in milliseconds (default 24 hours).
     */
    private long expirationMs = 86400000L;

    /**
     * Authoritative token issuer claim (iss) for user tokens.
     */
    private String issuer = "hyrrapp";

    /**
     * Authoritative token audience claim (aud) for user tokens.
     */
    private String audience = "hyrrapp-api";

    /**
     * Token issuer claim for internal service-to-service tokens.
     */
    private String serviceIssuer = "hyrrapp-service";

    /**
     * Default service audience claim for internal service calls.
     */
    private String serviceAudience = "hyrrapp-internal";

    /**
     * Whether strict issuer claim validation is enforced.
     */
    private boolean requireIssuerValidation = false;

    /**
     * Whether strict audience claim validation is enforced.
     */
    private boolean requireAudienceValidation = false;

    /**
     * Maximum allowed clock skew in seconds for token expiration and not-before checks.
     */
    private long clockSkewSeconds = 30L;
}

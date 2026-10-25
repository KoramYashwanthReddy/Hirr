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
}

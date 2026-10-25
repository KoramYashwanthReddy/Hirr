package com.hyrrapp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Enterprise typed configuration properties for security, CORS policies, and data-at-rest encryption.
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.security")
public class HyrrappSecurityProperties {

    private Cors cors = new Cors();
    private Encryption encryption = new Encryption();

    @Data
    public static class Cors {
        /**
         * Comma-separated list of allowed origins for cross-origin resource sharing.
         */
        private String allowedOrigins = "http://localhost:3000,http://localhost:5500,http://localhost:8080";
    }

    @Data
    public static class Encryption {
        /**
         * Application-wide master encryption key reference for sensitive data protection at rest.
         */
        private String masterKey;
    }
}

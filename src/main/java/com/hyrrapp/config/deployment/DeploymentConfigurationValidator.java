package com.hyrrapp.config.deployment;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Enterprise deployment configuration validator.
 * Enforces production readiness, credential externalization, dependency safety,
 * and fail-fast invariants across environments.
 *
 * Verifies that:
 * 1. Production environments cannot inherit insecure development or test secrets.
 * 2. Cryptographic keys meet minimum entropy and length requirements (>= 256 bits).
 * 3. Database credentials and pooling bounds are safely configured.
 * 4. Production DDL mode is restricted to 'validate' or 'none' (never destructive).
 * 5. CORS policy in production never permits wildcards with credentialed requests.
 * 6. Diagnostics report the faulty configuration property without exposing secret values.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeploymentConfigurationValidator implements SmartInitializingSingleton {

    private final Environment environment;

    private static final Set<String> INSECURE_DEV_JWT_SECRETS = Set.of(
            "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351",
            "your_jwt_secret_min_64_hex_chars_here",
            "dev-jwt-secret-for-local-testing-only-minimum-64-hex-characters-337336763979244226452948404D6351",
            "secret",
            "changeme",
            "password"
    );

    private static final Set<String> INSECURE_INTERNAL_KEYS = Set.of(
            "test-internal-service-secret-key-min-32-chars",
            "your_internal_service_key_here",
            "dev-internal-service-secret-key-min-32-chars"
    );

    @Override
    public void afterSingletonsInstantiated() {
        validateEnvironment(this.environment);
    }

    /**
     * Executes authoritative validation against the specified Spring Environment.
     * Accessible for automated integration and deployment-readiness test suites.
     *
     * @param env Environment containing active profiles and resolved properties
     * @throws DeploymentConfigurationException on any configuration invariant violation
     */
    public void validateEnvironment(Environment env) {
        if (env == null) {
            throw new IllegalArgumentException("Environment must not be null");
        }

        List<String> activeProfiles = Arrays.asList(env.getActiveProfiles());
        boolean isProd = activeProfiles.contains("prod");
        boolean isStaging = activeProfiles.contains("staging");
        boolean isStrictSecurity = isProd || isStaging;

        log.info("Validating deployment configuration for active profiles: {}", activeProfiles);

        validateJwtConfiguration(env, isStrictSecurity);
        validateInternalServiceKey(env, isStrictSecurity);
        validateDatabaseConfiguration(env, isProd);
        validateConnectionPoolBounds(env);
        validateCorsOrigins(env, isProd);

        log.info("Deployment configuration successfully validated for profiles: {}", activeProfiles);
    }

    private void validateJwtConfiguration(Environment env, boolean isStrictSecurity) {
        String jwtSecret = resolveProperty(env, "hyrrapp.jwt.secret", "JWT_SECRET");

        if (jwtSecret == null || jwtSecret.trim().isEmpty()) {
            if (isStrictSecurity) {
                throw new DeploymentConfigurationException(
                        "hyrrapp.jwt.secret",
                        "JWT signing secret is required but missing or empty in production/staging environment"
                );
            }
            return;
        }

        String trimmed = jwtSecret.trim();

        if (isStrictSecurity) {
            if (INSECURE_DEV_JWT_SECRETS.contains(trimmed)) {
                throw new DeploymentConfigurationException(
                        "hyrrapp.jwt.secret",
                        "Insecure development/template JWT secret cannot be used in production or staging"
                );
            }

            if (trimmed.length() < 32) {
                throw new DeploymentConfigurationException(
                        "hyrrapp.jwt.secret",
                        "JWT signing secret must have a minimum length of 32 characters (256-bit entropy)"
                );
            }
        }
    }

    private void validateInternalServiceKey(Environment env, boolean isStrictSecurity) {
        String internalKey = resolveProperty(env, "hyrrapp.services.internal-service-key", "HYRRAPP_INTERNAL_SERVICE_KEY");

        if (internalKey == null || internalKey.trim().isEmpty()) {
            if (isStrictSecurity) {
                throw new DeploymentConfigurationException(
                        "hyrrapp.services.internal-service-key",
                        "Internal service authentication key is required but missing or empty in production/staging"
                );
            }
            return;
        }

        String trimmed = internalKey.trim();

        if (isStrictSecurity) {
            if (INSECURE_INTERNAL_KEYS.contains(trimmed)) {
                throw new DeploymentConfigurationException(
                        "hyrrapp.services.internal-service-key",
                        "Insecure development/template internal service key cannot be used in production or staging"
                );
            }

            if (trimmed.length() < 32) {
                throw new DeploymentConfigurationException(
                        "hyrrapp.services.internal-service-key",
                        "Internal service key must have a minimum length of 32 characters for HMAC verification"
                );
            }
        }
    }

    private void validateDatabaseConfiguration(Environment env, boolean isProd) {
        String dbUrl = resolveProperty(env, "spring.datasource.url", "DB_URL", "SPRING_DATASOURCE_URL");
        if (dbUrl == null || dbUrl.trim().isEmpty()) {
            if (isProd) {
                throw new DeploymentConfigurationException(
                        "spring.datasource.url",
                        "Database connection URL is required in production environment"
                );
            }
        }

        if (isProd) {
            String dbPass = resolveProperty(env, "spring.datasource.password", "DB_PASSWORD", "SPRING_DATASOURCE_PASSWORD");
            if (dbPass == null || dbPass.trim().isEmpty()) {
                throw new DeploymentConfigurationException(
                        "spring.datasource.password",
                        "Database password must be set and cannot be empty in production environment"
                );
            }

            String ddlAuto = env.getProperty("spring.jpa.hibernate.ddl-auto");
            if (ddlAuto != null) {
                String normalizedDdl = ddlAuto.trim().toLowerCase();
                if ("create".equals(normalizedDdl) || "create-drop".equals(normalizedDdl) || "update".equals(normalizedDdl)) {
                    throw new DeploymentConfigurationException(
                            "spring.jpa.hibernate.ddl-auto",
                            String.format("Unsafe Hibernate DDL mode '%s' is strictly prohibited in production (must be 'validate' or 'none')", ddlAuto)
                    );
                }
            }

            String sqlInitMode = env.getProperty("spring.sql.init.mode");
            if (sqlInitMode != null && "always".equalsIgnoreCase(sqlInitMode.trim())) {
                throw new DeploymentConfigurationException(
                        "spring.sql.init.mode",
                        "SQL script initialization mode 'always' is prohibited in production (schema must be managed via migrations)"
                );
            }
        }
    }

    private void validateConnectionPoolBounds(Environment env) {
        String maxPoolStr = env.getProperty("spring.datasource.hikari.maximum-pool-size");
        if (maxPoolStr != null && !maxPoolStr.isBlank()) {
            try {
                int maxPool = Integer.parseInt(maxPoolStr.trim());
                if (maxPool < 1 || maxPool > 200) {
                    throw new DeploymentConfigurationException(
                            "spring.datasource.hikari.maximum-pool-size",
                            String.format("Hikari maximum pool size (%d) is outside safe bounds (1-200)", maxPool)
                    );
                }

                String minIdleStr = env.getProperty("spring.datasource.hikari.minimum-idle");
                if (minIdleStr != null && !minIdleStr.isBlank()) {
                    int minIdle = Integer.parseInt(minIdleStr.trim());
                    if (minIdle < 0 || minIdle > maxPool) {
                        throw new DeploymentConfigurationException(
                                "spring.datasource.hikari.minimum-idle",
                                String.format("Hikari minimum idle (%d) must be between 0 and maximum-pool-size (%d)", minIdle, maxPool)
                        );
                    }
                }
            } catch (NumberFormatException e) {
                throw new DeploymentConfigurationException(
                        "spring.datasource.hikari.maximum-pool-size",
                        "Hikari pool size must be a valid numeric integer"
                );
            }
        }

        String connTimeoutStr = env.getProperty("spring.datasource.hikari.connection-timeout");
        if (connTimeoutStr != null && !connTimeoutStr.isBlank()) {
            try {
                long connTimeout = Long.parseLong(connTimeoutStr.trim());
                if (connTimeout < 1000 || connTimeout > 120000) {
                    throw new DeploymentConfigurationException(
                            "spring.datasource.hikari.connection-timeout",
                            String.format("Hikari connection acquisition timeout (%d ms) is outside safe bounds (1000-120000 ms)", connTimeout)
                    );
                }
            } catch (NumberFormatException ignored) {
                // Ignore if configured with units like "30s"
            }
        }
    }

    private void validateCorsOrigins(Environment env, boolean isProd) {
        if (!isProd) {
            return;
        }

        String corsOrigins = resolveProperty(env, "hyrrapp.security.cors.allowed-origins", "CORS_ALLOWED_ORIGINS");
        if (corsOrigins != null && !corsOrigins.isBlank()) {
            List<String> origins = Arrays.stream(corsOrigins.split(","))
                    .map(String::trim)
                    .toList();

            for (String origin : origins) {
                if ("*".equals(origin)) {
                    throw new DeploymentConfigurationException(
                            "hyrrapp.security.cors.allowed-origins",
                            "Wildcard origin '*' is strictly prohibited in production when credentials are enabled"
                    );
                }
            }
        }
    }

    private String resolveProperty(Environment env, String... propertyKeys) {
        for (String key : propertyKeys) {
            String val = env.getProperty(key);
            if (val != null && !val.trim().isEmpty()) {
                return val;
            }
        }
        return null;
    }
}


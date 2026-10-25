package com.hyrrapp.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Enterprise startup configuration validator ensuring that critical configuration constraints
 * and security invariants are strictly enforced before serving traffic.
 *
 * Verifies that production environments never run with unsafe placeholder secrets
 * or missing mandatory database credentials, without leaking secret values to logs.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConfigurationSafetyValidator implements SmartInitializingSingleton {

    private static final Set<String> PROHIBITED_PRODUCTION_SECRETS = Set.of(
            "your_jwt_secret_min_64_hex_chars_here",
            "your_database_password_here",
            "your_redis_password_here",
            "your_internal_service_key_here",
            "internal-service-secret-key-min-32-chars-long",
            "secret",
            "password",
            "change-me",
            "changeme",
            "12345678",
            "admin"
    );

    private final Environment environment;

    @Override
    public void afterSingletonsInstantiated() {
        validateConfigurationSafety();
    }

    public void validateConfigurationSafety() {
        boolean isProduction = isProductionEnvironment();
        String jwtSecret = environment.getProperty("hyrrapp.jwt.secret");

        // 1. JWT Key Material Validation
        if (StringUtils.hasText(jwtSecret)) {
            String normalizedSecret = jwtSecret.trim();
            if (isProduction && isProhibitedSecret(normalizedSecret)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.jwt.secret]: Production environment cannot use placeholder or insecure credentials."
                );
            }
            byte[] keyBytes = normalizedSecret.getBytes(StandardCharsets.UTF_8);
            if (keyBytes.length < 32) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.jwt.secret]: JWT key material must contain at least 256 bits (32 bytes)."
                );
            }
            log.info("Configuration validated: hyrrapp.jwt.secret has valid key length ({} bytes), secret masked: {}",
                    keyBytes.length, maskSecret(normalizedSecret));
        } else if (isProduction) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.jwt.secret]: Missing mandatory JWT secret in production environment."
            );
        }

        // 2. Production Database & Redis Invariant Validation
        if (isProduction) {
            String datasourceUrl = environment.getProperty("spring.datasource.url");
            String datasourcePassword = environment.getProperty("spring.datasource.password");

            if (StringUtils.hasText(datasourceUrl) && datasourceUrl.contains(":h2:mem:")) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.datasource.url]: In-memory H2 database is prohibited in production."
                );
            }

            if (StringUtils.hasText(datasourcePassword) && isProhibitedSecret(datasourcePassword)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.datasource.password]: Production database password cannot use placeholder credentials."
                );
            }

            String redisEnabledStr = environment.getProperty("app.redis.enabled", "false");
            boolean redisEnabled = "true".equalsIgnoreCase(redisEnabledStr);
            if (redisEnabled) {
                String redisHost = environment.getProperty("app.redis.host", environment.getProperty("spring.data.redis.host"));
                if (!StringUtils.hasText(redisHost)) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [app.redis.host]: Redis is enabled in production but host is unspecified."
                    );
                }
            }

            String internalKey = environment.getProperty("hyrrapp.services.internal-service-key",
                    environment.getProperty("HYRRAPP_INTERNAL_SERVICE_KEY"));
            if (StringUtils.hasText(internalKey)) {
                String normalizedKey = internalKey.trim();
                if (isProhibitedSecret(normalizedKey)) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [hyrrapp.services.internal-service-key]: Production environment cannot use placeholder or insecure credentials."
                    );
                }
                if (normalizedKey.getBytes(StandardCharsets.UTF_8).length < 32) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [hyrrapp.services.internal-service-key]: Internal service key must contain at least 256 bits (32 bytes)."
                    );
                }
            }
            log.info("Production configuration safety invariants successfully verified.");
        }
    }

    public boolean isProductionEnvironment() {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        if (activeProfiles.contains("prod") || activeProfiles.contains("production")) {
            return true;
        }
        String appEnv = environment.getProperty("APP_ENV");
        return "prod".equalsIgnoreCase(appEnv) || "production".equalsIgnoreCase(appEnv);
    }

    public static boolean isProhibitedSecret(String candidate) {
        if (!StringUtils.hasText(candidate)) {
            return false;
        }
        return PROHIBITED_PRODUCTION_SECRETS.contains(candidate.trim().toLowerCase());
    }

    /**
     * Safely masks a sensitive secret string so that it can be referenced in logs or diagnostics
     * without disclosing the actual secret material.
     */
    public static String maskSecret(String secret) {
        if (!StringUtils.hasText(secret)) {
            return "[EMPTY]";
        }
        return "[PROTECTED - " + secret.length() + " chars]";
    }
}

package com.hyrrapp.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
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
            "your_razorpay_key_id_here",
            "your_razorpay_key_secret_here",
            "your_razorpay_webhook_secret_here",
            "rzp_test_mockkey12345",
            "mock_secret_key_rzp_12345",
            "your_gmail_app_password_here",
            "your_google_oauth_client_secret_here",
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

        if (isProduction) {
            String encryptionMasterKey = environment.getProperty("hyrrapp.security.encryption.master-key",
                    environment.getProperty("hyrrapp.integration.vault.master-key"));
            validateDedicatedEncryptionKey(encryptionMasterKey, jwtSecret);

            String serviceJwtSecret = environment.getProperty("hyrrapp.jwt.service-secret");
            if (!StringUtils.hasText(serviceJwtSecret)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.jwt.service-secret]: Missing mandatory service JWT signing key in production environment."
                );
            }
            String normalizedServiceSecret = serviceJwtSecret.trim();
            if (isProhibitedSecret(normalizedServiceSecret)
                    || normalizedServiceSecret.toLowerCase(java.util.Locale.ROOT).contains("change_me")
                    || normalizedServiceSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.jwt.service-secret]: Service JWT signing key must be non-placeholder and contain at least 256 bits (32 bytes)."
                );
            }
            if (StringUtils.hasText(jwtSecret)
                    && java.security.MessageDigest.isEqual(
                    jwtSecret.trim().getBytes(StandardCharsets.UTF_8),
                    normalizedServiceSecret.getBytes(StandardCharsets.UTF_8))) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.jwt.service-secret]: User and service JWT signing keys must be distinct."
                );
            }
        }

        if (isProduction) {
            String supportWebhookSecret = environment.getProperty("hyrrapp.support.omnichannel.webhook-signing-key");
            if (!StringUtils.hasText(supportWebhookSecret)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.support.omnichannel.webhook-signing-key]: Missing mandatory support webhook signing key in production environment."
                );
            }
            String normalizedSupportWebhookSecret = supportWebhookSecret.trim();
            if (isProhibitedSecret(normalizedSupportWebhookSecret)
                    || normalizedSupportWebhookSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.support.omnichannel.webhook-signing-key]: Production support webhook signing key must be non-placeholder and contain at least 256 bits (32 bytes)."
                );
            }
        }

        // 2. Production Database, Flyway & Redis Invariant Validation
        if (isProduction) {
            String datasourceUrl = environment.getProperty("spring.datasource.url");
            String datasourceUsername = environment.getProperty("spring.datasource.username");
            String datasourcePassword = environment.getProperty("spring.datasource.password");

            if (!StringUtils.hasText(datasourceUrl)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.datasource.url]: Missing mandatory datasource URL in production."
                );
            }
            if (datasourceUrl.contains(":h2:mem:")) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.datasource.url]: In-memory H2 database is prohibited in production."
                );
            }
            if (!hasCertificateVerifiedPgSslMode(datasourceUrl)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.datasource.url]: PostgreSQL connection in production must enforce certificate-verified TLS (sslmode=verify-full or sslmode=verify-ca)."
                );
            }

            if (!StringUtils.hasText(datasourceUsername) || "postgres".equalsIgnoreCase(datasourceUsername.trim())) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.datasource.username]: Production runtime database user must be a dedicated non-superuser role (not 'postgres')."
                );
            }

            if (!StringUtils.hasText(datasourcePassword)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.datasource.password]: Missing mandatory database password in production."
                );
            }
            if (isProhibitedSecret(datasourcePassword)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.datasource.password]: Production database password cannot use placeholder credentials."
                );
            }

            boolean flywayEnabled = Boolean.parseBoolean(environment.getProperty("spring.flyway.enabled", "true"));
            if (flywayEnabled) {
                String flywayUser = environment.getProperty("spring.flyway.user");
                String flywayPassword = environment.getProperty("spring.flyway.password");
                if (!StringUtils.hasText(flywayUser) || "postgres".equalsIgnoreCase(flywayUser.trim())) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [spring.flyway.user]: Flyway must use a dedicated least-privilege migration role in production (superuser 'postgres' is prohibited)."
                    );
                }
                if (!StringUtils.hasText(flywayPassword) || isProhibitedSecret(flywayPassword.trim())) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [spring.flyway.password]: Flyway migration password cannot be missing or use placeholder credentials in production."
                    );
                }
            }

            String ddlAuto = environment.getProperty("spring.jpa.hibernate.ddl-auto", "validate").trim().toLowerCase(Locale.ROOT);
            if (!"validate".equals(ddlAuto) && !"none".equals(ddlAuto)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.jpa.hibernate.ddl-auto]: Production Hibernate DDL mode must be 'validate' or 'none' (found: '" + ddlAuto + "')."
                );
            }
            String sqlInitMode = environment.getProperty("spring.sql.init.mode", "never").trim().toLowerCase(Locale.ROOT);
            if (!"never".equals(sqlInitMode)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.sql.init.mode]: Production SQL init mode must be 'never'."
                );
            }

            String redisEnabledStr = environment.getProperty("app.redis.enabled", "false");
            boolean redisEnabled = "true".equalsIgnoreCase(redisEnabledStr);
            if (!redisEnabled) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [app.redis.enabled]: Redis-backed distributed locks are required in production to prevent duplicate billing jobs across instances."
                );
            }
            if (redisEnabled) {
                String redisHost = environment.getProperty("app.redis.host", environment.getProperty("spring.data.redis.host"));
                if (!StringUtils.hasText(redisHost)) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [app.redis.host]: Redis is enabled in production but host is unspecified."
                    );
                }
                String redisPassword = environment.getProperty("spring.data.redis.password",
                        environment.getProperty("REDIS_PASSWORD"));
                if (!StringUtils.hasText(redisPassword) || isProhibitedSecret(redisPassword.trim())) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [spring.data.redis.password]: Redis requires a non-placeholder password in production."
                    );
                }
                boolean redisSslEnabled = Boolean.parseBoolean(
                        environment.getProperty("spring.data.redis.ssl.enabled", "false"));
                if (!redisSslEnabled) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [spring.data.redis.ssl.enabled]: Redis TLS (spring.data.redis.ssl.enabled=true) is mandatory in production."
                    );
                }
                validateOptionalReadableFile("hyrrapp.redis.ssl.truststore-location");
                validateOptionalReadableFile("hyrrapp.redis.ssl.ca-cert-path");
            }

            boolean kafkaEnabled = Boolean.parseBoolean(environment.getProperty("hyrrapp.kafka.enabled", "false"));
            if (kafkaEnabled) {
                validateKafkaProductionSecurity();
            }

            boolean redisFallbackToMemory = Boolean.parseBoolean(
                    environment.getProperty("hyrrapp.redis.fallback-to-memory", "false"));
            if (redisFallbackToMemory) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.redis.fallback-to-memory]: In-memory Redis fallback is prohibited in production because it cannot provide cross-instance rate limiting, locking, or cache consistency."
                );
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

            // 3. Production Payment & Razorpay Invariants
            String razorpayKeyId = environment.getProperty("hyrrapp.payment.razorpay.key-id",
                    environment.getProperty("RAZORPAY_KEY_ID"));
            if (!StringUtils.hasText(razorpayKeyId)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [RAZORPAY_KEY_ID]: Missing mandatory Razorpay Key ID in production environment."
                );
            }
            if (StringUtils.hasText(razorpayKeyId)) {
                String normalizedRzpKey = razorpayKeyId.trim();
                if (isProhibitedSecret(normalizedRzpKey) || normalizedRzpKey.toLowerCase().contains("mock")) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [RAZORPAY_KEY_ID]: Production environment cannot use mock or insecure Razorpay credentials."
                    );
                }
            }

            String razorpayKeySecret = environment.getProperty("hyrrapp.payment.razorpay.key-secret",
                    environment.getProperty("RAZORPAY_KEY_SECRET"));
            if (!StringUtils.hasText(razorpayKeySecret)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [RAZORPAY_KEY_SECRET]: Missing mandatory Razorpay Key Secret in production environment."
                );
            }
            if (StringUtils.hasText(razorpayKeySecret)) {
                String normalizedSecret = razorpayKeySecret.trim();
                if (isProhibitedSecret(normalizedSecret) || normalizedSecret.toLowerCase().contains("mock")) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [RAZORPAY_KEY_SECRET]: Production environment cannot use mock or insecure Razorpay secrets."
                    );
                }
            }

            String razorpayWebhookSecret = environment.getProperty("hyrrapp.payment.razorpay.webhook-secret",
                    environment.getProperty("RAZORPAY_WEBHOOK_SECRET"));
            if (!StringUtils.hasText(razorpayWebhookSecret)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [RAZORPAY_WEBHOOK_SECRET]: Missing mandatory Razorpay Webhook Secret in production environment."
                );
            }
            if (StringUtils.hasText(razorpayWebhookSecret)) {
                String normalizedWebhookSecret = razorpayWebhookSecret.trim();
                if (isProhibitedSecret(normalizedWebhookSecret)) {
                    throw new IllegalStateException(
                            "CONFIGURATION REJECTED [RAZORPAY_WEBHOOK_SECRET]: Production environment cannot use placeholder or insecure webhook secrets."
                    );
                }
            }

            // 4. Production CORS Safety Invariants
            String corsOrigins = environment.getProperty("hyrrapp.security.cors.allowed-origins",
                    environment.getProperty("CORS_ALLOWED_ORIGINS"));
            if (StringUtils.hasText(corsOrigins)) {
                for (String origin : corsOrigins.split(",")) {
                    String trimmed = origin.trim();
                    if ("*".equals(trimmed)) {
                        throw new IllegalStateException(
                                "CONFIGURATION REJECTED [hyrrapp.security.cors.allowed-origins]: Wildcard CORS origin '*' is strictly prohibited in production."
                        );
                    }
                }
            }

            String passwordResetUrl = environment.getProperty("hyrrapp.auth.password-reset-url");
            if (!isPublicPasswordResetUrl(passwordResetUrl)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.auth.password-reset-url]: Production password reset URL must be a public HTTPS reset-password page URL without credentials, query, or fragment."
                );
            }

            // 5. Production Actuator Management Exposure Invariants
            String exposedActuator = environment.getProperty("management.endpoints.web.exposure.include");
            if (StringUtils.hasText(exposedActuator)) {
                Set<String> prohibitedActuators = Set.of("*", "env", "heapdump", "beans", "configprops", "threaddump");
                for (String ep : exposedActuator.split(",")) {
                    String trimmed = ep.trim().toLowerCase();
                    if (prohibitedActuators.contains(trimmed)) {
                        throw new IllegalStateException(
                                "CONFIGURATION REJECTED [management.endpoints.web.exposure.include]: Sensitive actuator endpoint '" + ep.trim() + "' cannot be exposed in production."
                        );
                    }
                }
            }
            String healthDetails = environment.getProperty("management.endpoint.health.show-details", "when_authorized");
            if ("always".equalsIgnoreCase(healthDetails.trim())) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [management.endpoint.health.show-details]: 'always' is prohibited in production; use 'when_authorized' or 'never'."
                );
            }

            log.info("Production configuration safety invariants successfully verified.");
        }
    }

    private boolean hasCertificateVerifiedPgSslMode(String datasourceUrl) {
        String normalized = datasourceUrl.toLowerCase(Locale.ROOT);
        return normalized.contains("sslmode=verify-full") || normalized.contains("sslmode=verify-ca");
    }

    private void validateOptionalReadableFile(String propertyName) {
        String pathValue = environment.getProperty(propertyName);
        if (StringUtils.hasText(pathValue)) {
            Path path = Path.of(pathValue.trim());
            if (!Files.isReadable(path)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [" + propertyName + "]: Configured certificate/truststore file is not readable: " + path
                );
            }
        }
    }

    private void validateKafkaProductionSecurity() {
        String protocol = environment.getProperty("hyrrapp.kafka.security-protocol", "PLAINTEXT").trim();
        if (!"SASL_SSL".equalsIgnoreCase(protocol) && !"SSL".equalsIgnoreCase(protocol)) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.kafka.security-protocol]: Production Kafka transport must use SASL_SSL or SSL (found: '" + protocol + "')."
            );
        }
        if ("SASL_SSL".equalsIgnoreCase(protocol)) {
            String mechanism = environment.getProperty("hyrrapp.kafka.sasl-mechanism");
            String jaasConfig = environment.getProperty("hyrrapp.kafka.sasl-jaas-config");
            if (!StringUtils.hasText(mechanism)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.kafka.sasl-mechanism]: SASL mechanism is required when SASL_SSL is active."
                );
            }
            if (!StringUtils.hasText(jaasConfig) || isProhibitedSecret(jaasConfig.trim())) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.kafka.sasl-jaas-config]: Valid SASL JAAS credentials are required for authenticated Kafka transport in production."
                );
            }
        }
        String truststoreLocation = environment.getProperty("hyrrapp.kafka.ssl-truststore-location");
        String truststorePassword = environment.getProperty("hyrrapp.kafka.ssl-truststore-password");
        if (!StringUtils.hasText(truststoreLocation) || !Files.isReadable(Path.of(truststoreLocation.trim()))) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.kafka.ssl-truststore-location]: Readable Kafka SSL truststore is required in production."
            );
        }
        if (!StringUtils.hasText(truststorePassword) || isProhibitedSecret(truststorePassword.trim())) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.kafka.ssl-truststore-password]: Kafka SSL truststore password is required in production."
            );
        }
        String endpointAlg = environment.getProperty("hyrrapp.kafka.ssl-endpoint-identification-algorithm", "https");
        if (!"https".equalsIgnoreCase(endpointAlg.trim())) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.kafka.ssl-endpoint-identification-algorithm]: Kafka TLS hostname verification ('https') cannot be disabled in production."
            );
        }
    }

    private boolean isPublicPasswordResetUrl(String value) {
        if (!StringUtils.hasText(value)) return false;
        try {
            URI uri = URI.create(value.trim()).normalize();
            String host = uri.getHost();
            String path = uri.getPath();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || host.isBlank()
                    || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
                return false;
            }
            String normalizedHost = host.toLowerCase(java.util.Locale.ROOT);
            boolean ipLiteral = normalizedHost.contains(":")
                    || normalizedHost.matches("\\d{1,3}(\\.\\d{1,3}){3}");
            if (ipLiteral || !normalizedHost.contains(".") || normalizedHost.equals("localhost")
                    || normalizedHost.endsWith(".localhost") || normalizedHost.endsWith(".local")
                    || normalizedHost.endsWith(".internal") || normalizedHost.endsWith(".test")
                    || normalizedHost.endsWith(".example") || normalizedHost.endsWith(".invalid")) {
                return false;
            }
            return path != null && (path.endsWith("/auth/reset-password")
                    || path.endsWith("/auth/reset-password/")) && !path.contains("..")
                    && uri.isAbsolute() && !uri.isOpaque();
        } catch (IllegalArgumentException invalidUrl) {
            return false;
        }
    }

    private void validateDedicatedEncryptionKey(String encryptionMasterKey, String jwtSecret) {
        if (!StringUtils.hasText(encryptionMasterKey)) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.security.encryption.master-key]: "
                            + "Missing dedicated KMS/Vault-managed billing encryption key in production environment."
            );
        }

        String normalizedKey = encryptionMasterKey.trim();
        if (isProhibitedSecret(normalizedKey)
                || normalizedKey.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.security.encryption.master-key]: "
                            + "Billing encryption key must be non-placeholder and contain at least 256 bits (32 bytes)."
            );
        }
        if (StringUtils.hasText(jwtSecret)
                && java.security.MessageDigest.isEqual(
                jwtSecret.trim().getBytes(StandardCharsets.UTF_8),
                normalizedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.security.encryption.master-key]: "
                            + "Billing encryption and JWT signing keys must be distinct."
            );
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

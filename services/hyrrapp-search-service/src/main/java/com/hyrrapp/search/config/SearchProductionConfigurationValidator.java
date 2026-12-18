package com.hyrrapp.search.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * Fail-closed startup configuration validator for hyrrapp-search-service.
 * Enforces production security invariants for secrets, PostgreSQL TLS, least-privilege Flyway,
 * Hibernate validation, restricted health details, Redis TLS, OpenSearch security, and Kafka SASL_SSL.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SearchProductionConfigurationValidator implements SmartInitializingSingleton {

    private static final Set<String> PROHIBITED_SECRETS = Set.of(
            "secret",
            "password",
            "change-me",
            "changeme",
            "admin",
            "12345678",
            "internal-service-secret-key-min-32-chars-long",
            "your_jwt_secret_min_64_hex_chars_here",
            "your_database_password_here",
            "your_redis_password_here"
    );

    private final Environment environment;

    @Override
    public void afterSingletonsInstantiated() {
        validateConfigurationSafety();
    }

    public void validateConfigurationSafety() {
        if (!isProductionProfile()) {
            return;
        }

        validateSecret("hyrrapp.security.jwt.secret", 32);
        validateSecret("hyrrapp.services.internal-service-key", 32);

        validateDatabaseAndFlyway();
        validateJpaAndActuator();
        validateRedisSecurity();
        validateOpenSearchSecurity();
        validateKafkaIngestionSecurity();

        log.info("Search Service production configuration safety invariants successfully verified.");
    }

    private boolean isProductionProfile() {
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> "prod".equalsIgnoreCase(p) || "production".equalsIgnoreCase(p));
    }

    private void validateSecret(String propertyName, int minBytes) {
        String value = environment.getProperty(propertyName);
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [" + propertyName + "]: Missing mandatory secret in production."
            );
        }
        String normalized = value.trim();
        if (isProhibitedSecret(normalized) || normalized.getBytes(StandardCharsets.UTF_8).length < minBytes) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [" + propertyName + "]: Secret must be non-placeholder and at least " + minBytes + " bytes."
            );
        }
    }

    private void validateDatabaseAndFlyway() {
        String url = environment.getProperty("spring.datasource.url");
        if (!StringUtils.hasText(url) || url.contains(":h2:mem:")) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [spring.datasource.url]: Production requires a valid PostgreSQL datasource URL (H2 is prohibited)."
            );
        }
        String lowerUrl = url.toLowerCase(Locale.ROOT);
        if (!lowerUrl.contains("sslmode=verify-full") && !lowerUrl.contains("sslmode=verify-ca")) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [spring.datasource.url]: Production PostgreSQL URL must enforce certificate-verified TLS (sslmode=verify-full or sslmode=verify-ca)."
            );
        }

        String dbUser = environment.getProperty("spring.datasource.username");
        if (!StringUtils.hasText(dbUser) || "postgres".equalsIgnoreCase(dbUser.trim())) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [spring.datasource.username]: Production runtime database user must be a dedicated non-superuser role."
            );
        }

        String dbPass = environment.getProperty("spring.datasource.password");
        if (!StringUtils.hasText(dbPass) || isProhibitedSecret(dbPass.trim())) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [spring.datasource.password]: Production database password must be non-empty and non-placeholder."
            );
        }

        boolean flywayEnabled = Boolean.parseBoolean(environment.getProperty("spring.flyway.enabled", "true"));
        if (flywayEnabled) {
            String flywayUser = environment.getProperty("spring.flyway.user");
            String flywayPass = environment.getProperty("spring.flyway.password");
            if (!StringUtils.hasText(flywayUser) || "postgres".equalsIgnoreCase(flywayUser.trim())) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.flyway.user]: Flyway must use a dedicated least-privilege migration role in production."
                );
            }
            if (!StringUtils.hasText(flywayPass) || isProhibitedSecret(flywayPass.trim())) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [spring.flyway.password]: Flyway migration password must be non-empty and non-placeholder."
                );
            }
        }
    }

    private void validateJpaAndActuator() {
        String ddlAuto = environment.getProperty("spring.jpa.hibernate.ddl-auto", "none").trim().toLowerCase(Locale.ROOT);
        if (!"validate".equals(ddlAuto)) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [spring.jpa.hibernate.ddl-auto]: Search Service production profile must enforce Hibernate schema validation ('validate')."
            );
        }

        String sqlInit = environment.getProperty("spring.sql.init.mode", "never").trim().toLowerCase(Locale.ROOT);
        if (!"never".equals(sqlInit)) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [spring.sql.init.mode]: Production SQL init mode must be 'never'."
            );
        }

        String showDetails = environment.getProperty("management.endpoint.health.show-details", "never").trim().toLowerCase(Locale.ROOT);
        if ("always".equals(showDetails)) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [management.endpoint.health.show-details]: 'always' is prohibited in production; use 'when_authorized' or 'never'."
            );
        }
    }

    private void validateRedisSecurity() {
        boolean redisEnabled = Boolean.parseBoolean(environment.getProperty("hyrrapp.search.cache.redis-enabled", "false"));
        if (!redisEnabled) {
            return;
        }
        boolean sslEnabled = Boolean.parseBoolean(environment.getProperty("spring.data.redis.ssl.enabled", "false"));
        if (!sslEnabled) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [spring.data.redis.ssl.enabled]: Redis TLS is mandatory in production when Redis caching is enabled."
            );
        }
        String redisPassword = environment.getProperty("spring.data.redis.password");
        if (!StringUtils.hasText(redisPassword) || isProhibitedSecret(redisPassword.trim())) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [spring.data.redis.password]: Redis requires a non-placeholder password in production."
            );
        }
        validateOptionalReadableFile("hyrrapp.search.cache.redis-ssl-truststore-path");
        validateOptionalReadableFile("hyrrapp.search.cache.redis-ssl-ca-cert-path");
    }

    private void validateOpenSearchSecurity() {
        boolean osEnabled = Boolean.parseBoolean(environment.getProperty("hyrrapp.search.opensearch.enabled", "false"));
        if (!osEnabled) {
            return;
        }
        boolean tlsEnabled = Boolean.parseBoolean(environment.getProperty("hyrrapp.search.opensearch.tls-enabled", "false"));
        if (!tlsEnabled) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.search.opensearch.tls-enabled]: OpenSearch TLS is mandatory in production."
            );
        }
        boolean hostnameVerification = Boolean.parseBoolean(
                environment.getProperty("hyrrapp.search.opensearch.hostname-verification", "true"));
        if (!hostnameVerification) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.search.opensearch.hostname-verification]: OpenSearch TLS hostname verification cannot be disabled in production."
            );
        }
        String hosts = environment.getProperty("hyrrapp.search.opensearch.hosts", "");
        if (!StringUtils.hasText(hosts)) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.search.opensearch.hosts]: OpenSearch hosts must be configured in production."
            );
        }
        for (String host : hosts.split(",")) {
            String trimmed = host.trim().toLowerCase(Locale.ROOT);
            if (!trimmed.isEmpty() && !trimmed.startsWith("https://")) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.search.opensearch.hosts]: All production OpenSearch hosts must use https://."
                );
            }
        }
        String username = environment.getProperty("hyrrapp.search.opensearch.username");
        String password = environment.getProperty("hyrrapp.search.opensearch.password");
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password) || isProhibitedSecret(password.trim())) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.search.opensearch.username/password]: Authenticated OpenSearch credentials are required in production."
            );
        }
        validateOptionalReadableFile("hyrrapp.search.opensearch.ssl-truststore-path");
        validateOptionalReadableFile("hyrrapp.search.opensearch.ssl-ca-cert-path");
    }

    private void validateKafkaIngestionSecurity() {
        boolean ingestionEnabled = Boolean.parseBoolean(environment.getProperty("hyrrapp.search.ingestion.enabled", "true"));
        if (!ingestionEnabled) {
            return;
        }
        String protocol = environment.getProperty("hyrrapp.search.ingestion.security-protocol", "PLAINTEXT").trim();
        if (!"SASL_SSL".equalsIgnoreCase(protocol) && !"SSL".equalsIgnoreCase(protocol)) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.search.ingestion.security-protocol]: Production Kafka ingestion must use SASL_SSL or SSL (found: '" + protocol + "')."
            );
        }
        if ("SASL_SSL".equalsIgnoreCase(protocol)) {
            String mechanism = environment.getProperty("hyrrapp.search.ingestion.sasl-mechanism");
            String jaasConfig = environment.getProperty("hyrrapp.search.ingestion.sasl-jaas-config");
            if (!StringUtils.hasText(mechanism)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.search.ingestion.sasl-mechanism]: SASL mechanism is required in production."
                );
            }
            if (!StringUtils.hasText(jaasConfig) || isProhibitedSecret(jaasConfig.trim())) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.search.ingestion.sasl-jaas-config]: Authenticated Kafka SASL JAAS credentials are required in production."
                );
            }
        }
        String truststore = environment.getProperty("hyrrapp.search.ingestion.ssl-truststore-location");
        String truststorePass = environment.getProperty("hyrrapp.search.ingestion.ssl-truststore-password");
        if (!StringUtils.hasText(truststore) || !Files.isReadable(Path.of(truststore.trim()))) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.search.ingestion.ssl-truststore-location]: Readable Kafka SSL truststore is required in production."
            );
        }
        if (!StringUtils.hasText(truststorePass) || isProhibitedSecret(truststorePass.trim())) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.search.ingestion.ssl-truststore-password]: Kafka SSL truststore password is required in production."
            );
        }
        String endpointAlg = environment.getProperty("hyrrapp.search.ingestion.ssl-endpoint-identification-algorithm", "https");
        if (!"https".equalsIgnoreCase(endpointAlg.trim())) {
            throw new IllegalStateException(
                    "CONFIGURATION REJECTED [hyrrapp.search.ingestion.ssl-endpoint-identification-algorithm]: Kafka TLS hostname verification ('https') cannot be disabled in production."
            );
        }
    }

    private void validateOptionalReadableFile(String propertyName) {
        String value = environment.getProperty(propertyName);
        if (StringUtils.hasText(value)) {
            Path path = Path.of(value.trim());
            if (!Files.isReadable(path)) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [" + propertyName + "]: Configured certificate/truststore file is not readable: " + path
                );
            }
        }
    }

    private static boolean isProhibitedSecret(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        return PROHIBITED_SECRETS.contains(lower) || lower.contains("change_me") || lower.contains("changeme");
    }
}

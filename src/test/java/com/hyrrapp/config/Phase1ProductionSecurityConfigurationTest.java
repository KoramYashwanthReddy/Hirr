package com.hyrrapp.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Phase 1: Production Security & Configuration Fail-Closed Validation")
class Phase1ProductionSecurityConfigurationTest {

    @TempDir
    Path tempDir;

    private MockEnvironment baseProdEnv() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("hyrrapp.jwt.secret", "prod-jwt-signing-material-minimum-32-bytes-0123456789");
        env.setProperty("hyrrapp.jwt.service-secret", "prod-service-jwt-signing-material-minimum-32-bytes-9876543210");
        env.setProperty("hyrrapp.security.encryption.master-key", "prod-billing-encryption-key-minimum-32-bytes-abcdef");
        env.setProperty("hyrrapp.support.omnichannel.webhook-signing-key", "prod-support-webhook-signing-key-min-32-bytes-xyz");
        env.setProperty("hyrrapp.payment.razorpay.key-id", "rzp_live_phase1_validation");
        env.setProperty("hyrrapp.payment.razorpay.key-secret", "rzp_live_secret_phase1_validation_material");
        env.setProperty("hyrrapp.payment.razorpay.webhook-secret", "rzp_webhook_secret_phase1_validation_material");
        env.setProperty("hyrrapp.auth.password-reset-url", "https://app.hyrrapp.com/auth/reset-password/");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres-prod:5432/hyrrapp?sslmode=verify-full");
        env.setProperty("spring.datasource.username", "hyrrapp_app");
        env.setProperty("spring.datasource.password", "prod_runtime_db_credential_98765");
        env.setProperty("spring.flyway.enabled", "true");
        env.setProperty("spring.flyway.user", "hyrrapp_migrator");
        env.setProperty("spring.flyway.password", "prod_migrator_db_credential_98765");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");
        env.setProperty("spring.sql.init.mode", "never");
        env.setProperty("app.redis.enabled", "true");
        env.setProperty("app.redis.host", "redis-prod");
        env.setProperty("spring.data.redis.ssl.enabled", "true");
        env.setProperty("spring.data.redis.password", "prod_redis_credential_98765");
        env.setProperty("hyrrapp.redis.fallback-to-memory", "false");
        env.setProperty("management.endpoints.web.exposure.include", "health,info,metrics");
        env.setProperty("management.endpoint.health.show-details", "when_authorized");
        return env;
    }

    @Test
    @DisplayName("Valid Phase 1 production configuration passes validation")
    void validProdConfigPasses() {
        assertThatCode(() -> new ConfigurationSafetyValidator(baseProdEnv()).validateConfigurationSafety())
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Rejects PostgreSQL connection without certificate-verified TLS (sslmode=require)")
    void rejectsPostgresWithoutCertificateVerifiedTls() {
        MockEnvironment env = baseProdEnv();
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres-prod:5432/hyrrapp?sslmode=require");

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sslmode=verify-full");
    }

    @Test
    @DisplayName("Rejects PostgreSQL superuser 'postgres' as runtime datasource username")
    void rejectsPostgresSuperuserRuntimeUser() {
        MockEnvironment env = baseProdEnv();
        env.setProperty("spring.datasource.username", "postgres");

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("non-superuser role");
    }

    @Test
    @DisplayName("Rejects PostgreSQL superuser 'postgres' for Flyway migrations")
    void rejectsPostgresSuperuserFlywayUser() {
        MockEnvironment env = baseProdEnv();
        env.setProperty("spring.flyway.user", "postgres");

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("least-privilege migration role");
    }

    @Test
    @DisplayName("Rejects Redis without TLS in production")
    void rejectsRedisWithoutTls() {
        MockEnvironment env = baseProdEnv();
        env.setProperty("spring.data.redis.ssl.enabled", "false");

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Redis TLS");
    }

    @Test
    @DisplayName("Rejects Kafka PLAINTEXT transport when Kafka is enabled in production")
    void rejectsKafkaPlaintextWhenEnabled() {
        MockEnvironment env = baseProdEnv();
        env.setProperty("hyrrapp.kafka.enabled", "true");
        env.setProperty("hyrrapp.kafka.security-protocol", "PLAINTEXT");

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SASL_SSL");
    }

    @Test
    @DisplayName("Accepts Kafka SASL_SSL with readable truststore and hostname verification")
    void acceptsValidKafkaSaslSsl() throws Exception {
        Path truststore = tempDir.resolve("kafka-truststore.p12");
        Files.writeString(truststore, "dummy-truststore-bytes");

        MockEnvironment env = baseProdEnv();
        env.setProperty("hyrrapp.kafka.enabled", "true");
        env.setProperty("hyrrapp.kafka.security-protocol", "SASL_SSL");
        env.setProperty("hyrrapp.kafka.sasl-mechanism", "SCRAM-SHA-512");
        env.setProperty("hyrrapp.kafka.sasl-jaas-config", "org.apache.kafka.common.security.scram.ScramLoginModule required username=\"svc\" password=\"prod-kafka-pass\";");
        env.setProperty("hyrrapp.kafka.ssl-truststore-location", truststore.toString());
        env.setProperty("hyrrapp.kafka.ssl-truststore-password", "prod_truststore_pass_123");
        env.setProperty("hyrrapp.kafka.ssl-endpoint-identification-algorithm", "https");

        assertThatCode(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Rejects unrestricted actuator health details in production")
    void rejectsUnrestrictedActuatorHealthDetails() {
        MockEnvironment env = baseProdEnv();
        env.setProperty("management.endpoint.health.show-details", "always");

        assertThatThrownBy(() -> new ConfigurationSafetyValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("when_authorized");
    }
}

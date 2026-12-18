package com.hyrrapp.search.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Phase 1: Search Service Fail-Closed Production Configuration Validator")
class SearchProductionConfigurationValidatorTest {

    @TempDir
    Path tempDir;

    private MockEnvironment validProdEnv() throws Exception {
        Path truststore = tempDir.resolve("kafka-truststore.p12");
        Files.writeString(truststore, "test-truststore");
        Path caCert = tempDir.resolve("ca.crt");
        Files.writeString(caCert, "test-ca");

        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("hyrrapp.security.jwt.secret", "prod-search-jwt-signing-material-minimum-32-bytes-0123456");
        env.setProperty("hyrrapp.services.internal-service-key", "prod-search-internal-service-key-min-32-bytes-0123456");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres-prod:5433/hyrrapp_search?sslmode=verify-full");
        env.setProperty("spring.datasource.username", "hyrrapp_search_user");
        env.setProperty("spring.datasource.password", "prod_search_db_credential_98765");
        env.setProperty("spring.flyway.enabled", "true");
        env.setProperty("spring.flyway.user", "hyrrapp_migrator");
        env.setProperty("spring.flyway.password", "prod_migrator_credential_98765");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");
        env.setProperty("spring.sql.init.mode", "never");
        env.setProperty("management.endpoint.health.show-details", "when_authorized");
        env.setProperty("hyrrapp.search.cache.redis-enabled", "true");
        env.setProperty("spring.data.redis.ssl.enabled", "true");
        env.setProperty("spring.data.redis.password", "prod_redis_credential_98765");
        env.setProperty("hyrrapp.search.cache.redis-ssl-ca-cert-path", caCert.toString());
        env.setProperty("hyrrapp.search.opensearch.enabled", "true");
        env.setProperty("hyrrapp.search.opensearch.tls-enabled", "true");
        env.setProperty("hyrrapp.search.opensearch.hostname-verification", "true");
        env.setProperty("hyrrapp.search.opensearch.hosts", "https://opensearch-prod:9200");
        env.setProperty("hyrrapp.search.opensearch.username", "hyrrapp_search_svc");
        env.setProperty("hyrrapp.search.opensearch.password", "prod_opensearch_credential_98765");
        env.setProperty("hyrrapp.search.opensearch.ssl-ca-cert-path", caCert.toString());
        env.setProperty("hyrrapp.search.ingestion.enabled", "true");
        env.setProperty("hyrrapp.search.ingestion.security-protocol", "SASL_SSL");
        env.setProperty("hyrrapp.search.ingestion.sasl-mechanism", "SCRAM-SHA-512");
        env.setProperty("hyrrapp.search.ingestion.sasl-jaas-config", "org.apache.kafka.common.security.scram.ScramLoginModule required username=\"svc\" password=\"prod-kafka\";");
        env.setProperty("hyrrapp.search.ingestion.ssl-truststore-location", truststore.toString());
        env.setProperty("hyrrapp.search.ingestion.ssl-truststore-password", "prod_truststore_pass");
        env.setProperty("hyrrapp.search.ingestion.ssl-endpoint-identification-algorithm", "https");
        return env;
    }

    @Test
    void validProdConfigurationPasses() throws Exception {
        assertThatCode(() -> new SearchProductionConfigurationValidator(validProdEnv()).validateConfigurationSafety())
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsHibernateDdlNoneInProd() throws Exception {
        MockEnvironment env = validProdEnv();
        env.setProperty("spring.jpa.hibernate.ddl-auto", "none");

        assertThatThrownBy(() -> new SearchProductionConfigurationValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("validate");
    }

    @Test
    void rejectsUnrestrictedHealthDetailsInProd() throws Exception {
        MockEnvironment env = validProdEnv();
        env.setProperty("management.endpoint.health.show-details", "always");

        assertThatThrownBy(() -> new SearchProductionConfigurationValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("when_authorized");
    }

    @Test
    void rejectsSuperuserFlywayUserInProd() throws Exception {
        MockEnvironment env = validProdEnv();
        env.setProperty("spring.flyway.user", "postgres");

        assertThatThrownBy(() -> new SearchProductionConfigurationValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("least-privilege migration role");
    }

    @Test
    void rejectsPlaintextOpenSearchHostInProd() throws Exception {
        MockEnvironment env = validProdEnv();
        env.setProperty("hyrrapp.search.opensearch.hosts", "http://opensearch-prod:9200");

        assertThatThrownBy(() -> new SearchProductionConfigurationValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("https://");
    }

    @Test
    void rejectsDisabledOpenSearchHostnameVerificationInProd() throws Exception {
        MockEnvironment env = validProdEnv();
        env.setProperty("hyrrapp.search.opensearch.hostname-verification", "false");

        assertThatThrownBy(() -> new SearchProductionConfigurationValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("hostname verification");
    }

    @Test
    void rejectsPlaintextKafkaIngestionInProd() throws Exception {
        MockEnvironment env = validProdEnv();
        env.setProperty("hyrrapp.search.ingestion.security-protocol", "PLAINTEXT");

        assertThatThrownBy(() -> new SearchProductionConfigurationValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SASL_SSL");
    }

    @Test
    void rejectsDisabledKafkaHostnameVerificationInProd() throws Exception {
        MockEnvironment env = validProdEnv();
        env.setProperty("hyrrapp.search.ingestion.ssl-endpoint-identification-algorithm", "");

        assertThatThrownBy(() -> new SearchProductionConfigurationValidator(env).validateConfigurationSafety())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("hostname verification");
    }
}

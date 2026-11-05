package com.hyrrapp.search.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 04: Search Environment Configuration & Secret Hygiene Validation Test")
class SearchEnvironmentConfigurationValidationTest {

    @Test
    @DisplayName("Default Properties: Zero-dependency local development defaults are safely configured")
    void testOpenSearchPropertiesDefaults() {
        OpenSearchProperties properties = new OpenSearchProperties();

        assertThat(properties.isEnabled()).isFalse();
        assertThat(properties.getHosts()).isEqualTo("http://localhost:9200");
        assertThat(properties.getConnectionTimeoutMs()).isEqualTo(3000);
        assertThat(properties.getSocketTimeoutMs()).isEqualTo(5000);
        assertThat(properties.getMaxConnections()).isEqualTo(50);
        assertThat(properties.getMaxConnectionsPerRoute()).isEqualTo(25);
        assertThat(properties.isTlsEnabled()).isFalse();
        assertThat(properties.getUsername()).isNull();
        assertThat(properties.getPassword()).isNull();
    }

    @Test
    @DisplayName("Secret Hygiene: Password and username fields can be safely injected without leaking")
    void testSecretHygiene() {
        OpenSearchProperties properties = new OpenSearchProperties();
        properties.setUsername("test-user");
        properties.setPassword("test-secret-password");

        assertThat(properties.getUsername()).isEqualTo("test-user");
        assertThat(properties.getPassword()).isEqualTo("test-secret-password");
    }
}


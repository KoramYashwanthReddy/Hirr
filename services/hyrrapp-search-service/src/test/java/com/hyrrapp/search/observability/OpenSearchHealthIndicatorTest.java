package com.hyrrapp.search.observability;

import com.hyrrapp.search.config.OpenSearchProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.transport.endpoints.BooleanResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@DisplayName("Module 04: OpenSearch Health and Infrastructure Validation Test")
class OpenSearchHealthIndicatorTest {

    private OpenSearchProperties properties;
    private ObjectProvider<OpenSearchClient> clientProvider;
    private OpenSearchClient mockClient;
    private OpenSearchHealthIndicator healthIndicator;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        properties = new OpenSearchProperties();
        clientProvider = mock(ObjectProvider.class);
        mockClient = mock(OpenSearchClient.class);
        healthIndicator = new OpenSearchHealthIndicator(properties, clientProvider);
    }

    @Test
    @DisplayName("Zero-Dependency Mode: OpenSearch disabled reports UP with LOCAL_FALLBACK")
    void testOpenSearchDisabled_reportsLocalFallback() {
        properties.setEnabled(false);

        Health health = healthIndicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("status", "LOCAL_FALLBACK");
        assertThat(health.getDetails()).containsEntry("engine", "LocalProjectionSearchEngine");
        assertThat(health.getDetails()).containsEntry("opensearchIntegration", "disabled");
        verifyNoInteractions(clientProvider);
    }

    @Test
    @DisplayName("Infrastructure Failure: Enabled but OpenSearchClient bean is unavailable reports DOWN")
    void testOpenSearchEnabled_clientBeanUnavailable_reportsDown() {
        properties.setEnabled(true);
        when(clientProvider.getIfAvailable()).thenReturn(null);

        Health health = healthIndicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("status", "UNCONFIGURED");
        assertThat(health.getDetails()).containsKey("error");
    }

    @Test
    @DisplayName("Live Cluster Ping Success: OpenSearch responds with true reports UP and HEALTHY")
    void testOpenSearchEnabled_pingSuccess_reportsHealthy() throws IOException {
        properties.setEnabled(true);
        properties.setHosts("http://localhost:9200");
        when(clientProvider.getIfAvailable()).thenReturn(mockClient);
        when(mockClient.ping()).thenReturn(new BooleanResponse(true));

        Health health = healthIndicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("status", "CONNECTED");
        assertThat(health.getDetails()).containsEntry("clusterState", "HEALTHY");
        assertThat(health.getDetails()).containsEntry("hosts", "http://localhost:9200");
    }

    @Test
    @DisplayName("Live Cluster Ping Failure: OpenSearch responds with false reports DOWN")
    void testOpenSearchEnabled_pingReturnsFalse_reportsUnresponsive() throws IOException {
        properties.setEnabled(true);
        properties.setHosts("http://localhost:9200");
        when(clientProvider.getIfAvailable()).thenReturn(mockClient);
        when(mockClient.ping()).thenReturn(new BooleanResponse(false));

        Health health = healthIndicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("status", "UNRESPONSIVE");
        assertThat(health.getDetails()).containsEntry("hosts", "http://localhost:9200");
    }

    @Test
    @DisplayName("Network Timeout / Exception: Ping throws IOException reports DOWN with error message")
    void testOpenSearchEnabled_pingThrowsException_reportsUnreachable() throws IOException {
        properties.setEnabled(true);
        properties.setHosts("http://localhost:9200");
        when(clientProvider.getIfAvailable()).thenReturn(mockClient);
        when(mockClient.ping()).thenThrow(new IOException("Connection refused: connect"));

        Health health = healthIndicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("status", "UNREACHABLE");
        assertThat(health.getDetails()).containsEntry("error", "Connection refused: connect");
    }
}


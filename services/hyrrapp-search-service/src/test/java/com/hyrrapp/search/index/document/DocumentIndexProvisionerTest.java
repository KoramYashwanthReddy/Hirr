package com.hyrrapp.search.index.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.index.ProvisioningResult;
import com.hyrrapp.search.index.ProvisioningStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.indices.OpenSearchIndicesClient;
import org.opensearch.client.transport.endpoints.BooleanResponse;
import org.springframework.beans.factory.ObjectProvider;

import java.io.IOException;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("Module 10: Document Index Provisioner Lifecycle Test")
class DocumentIndexProvisionerTest {

    private OpenSearchProperties properties;
    private ObjectProvider<OpenSearchClient> clientProvider;
    private OpenSearchClient mockClient;
    private OpenSearchIndicesClient mockIndicesClient;
    private DocumentIndexDefinition indexDefinition;
    private DocumentIndexMappingValidator validator;
    private ObjectMapper objectMapper;
    private DocumentIndexProvisioner provisioner;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        properties = new OpenSearchProperties();
        clientProvider = mock(ObjectProvider.class);
        mockClient = mock(OpenSearchClient.class);
        mockIndicesClient = mock(OpenSearchIndicesClient.class);
        indexDefinition = new DocumentIndexDefinition();
        objectMapper = new ObjectMapper();
        validator = new DocumentIndexMappingValidator(objectMapper);

        when(mockClient.indices()).thenReturn(mockIndicesClient);
        provisioner = new DocumentIndexProvisioner(properties, clientProvider, indexDefinition, validator, objectMapper);
    }

    @Test
    @DisplayName("Zero-Dependency Mode: When OpenSearch is disabled, provisioning skips gracefully")
    void testProvisionIndex_disabled_skipsGracefully() {
        properties.setEnabled(false);

        ProvisioningResult result = provisioner.provisionIndex();

        assertThat(result.status()).isEqualTo(ProvisioningStatus.SKIPPED_DISABLED);
        assertThat(result.success()).isTrue();
        assertThat(result.indexName()).isEqualTo("hirrapp_documents_v1");
        verifyNoInteractions(clientProvider);
    }

    @Test
    @DisplayName("Client Unavailable: When OpenSearch is enabled but client bean is missing, returns ERROR")
    void testProvisionIndex_clientMissing_returnsError() {
        properties.setEnabled(true);
        when(clientProvider.getIfAvailable()).thenReturn(null);

        ProvisioningResult result = provisioner.provisionIndex();

        assertThat(result.status()).isEqualTo(ProvisioningStatus.ERROR);
        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("OpenSearchClient bean is not available");
    }

    @Test
    @DisplayName("Non-Destructive: When index already exists, returns ALREADY_EXISTS and preserves data")
    @SuppressWarnings("unchecked")
    void testProvisionIndex_alreadyExists_preservesIndex() throws IOException {
        properties.setEnabled(true);
        when(clientProvider.getIfAvailable()).thenReturn(mockClient);
        when(mockIndicesClient.exists(any(Function.class))).thenReturn(new BooleanResponse(true));

        ProvisioningResult result = provisioner.provisionIndex();

        assertThat(result.status()).isEqualTo(ProvisioningStatus.ALREADY_EXISTS);
        assertThat(result.success()).isTrue();
        assertThat(result.message()).contains("Preserved without modification");
        verify(mockIndicesClient, never()).create(any(Function.class));
    }

    @Test
    @DisplayName("Index Creation: When index does not exist, creates index and configures read/write aliases")
    @SuppressWarnings("unchecked")
    void testProvisionIndex_doesNotExist_createsIndexAndAliases() throws IOException {
        properties.setEnabled(true);
        when(clientProvider.getIfAvailable()).thenReturn(mockClient);
        when(mockIndicesClient.exists(any(Function.class))).thenReturn(new BooleanResponse(false));

        ProvisioningResult result = provisioner.provisionIndex();

        assertThat(result.status()).isEqualTo(ProvisioningStatus.CREATED);
        assertThat(result.success()).isTrue();
        assertThat(result.indexName()).isEqualTo("hirrapp_documents_v1");
        verify(mockIndicesClient, times(1)).create(any(Function.class));
    }

    @Test
    @DisplayName("Exception Handling: Cluster communication failure returns ERROR with diagnostic message")
    @SuppressWarnings("unchecked")
    void testProvisionIndex_clusterException_returnsError() throws IOException {
        properties.setEnabled(true);
        when(clientProvider.getIfAvailable()).thenReturn(mockClient);
        when(mockIndicesClient.exists(any(Function.class))).thenThrow(new IOException("Connection refused to OpenSearch"));

        ProvisioningResult result = provisioner.provisionIndex();

        assertThat(result.status()).isEqualTo(ProvisioningStatus.ERROR);
        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("Failed to provision document index");
        assertThat(result.message()).contains("Connection refused to OpenSearch");
    }
}


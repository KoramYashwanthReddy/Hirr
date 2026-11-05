package com.hyrrapp.search.backfill;

import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchDocumentId;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.ErrorCause;
import org.opensearch.client.opensearch.core.BulkRequest;
import org.opensearch.client.opensearch.core.BulkResponse;
import org.opensearch.client.opensearch.core.bulk.BulkResponseItem;
import org.springframework.beans.factory.ObjectProvider;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 12: Historical Batch Indexer & Bulk Processing Test")
class HistoricalBatchIndexerTest {

    @Mock
    private OpenSearchProperties properties;
    @Mock
    private ObjectProvider<OpenSearchClient> clientProvider;
    @Mock
    private OpenSearchClient openSearchClient;

    private CanonicalIndexRegistry indexRegistry;
    private HistoricalBatchIndexer batchIndexer;

    @BeforeEach
    void setUp() {
        indexRegistry = new CanonicalIndexRegistry();
        batchIndexer = new HistoricalBatchIndexer(properties, clientProvider, indexRegistry);
    }

    private SearchDocumentEnvelope createSampleDoc(Long id, SearchEntityType type) {
        return SearchDocumentEnvelope.builder()
                .id(SearchDocumentId.of(type, id).getValue())
                .entityType(type)
                .sourceId(id)
                .title("Sample Title " + id)
                .content("Sample Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();
    }

    @Test
    @DisplayName("Empty envelope list returns zero counts without error")
    void testEmptyEnvelopeList() {
        BatchIndexResult result = batchIndexer.indexBatch(IndexFamily.JOB, Collections.emptyList(), false);
        assertThat(result.getRequestedCount()).isZero();
        assertThat(result.getIndexedCount()).isZero();
        assertThat(result.getFailedCount()).isZero();
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    @DisplayName("Dry-run skips client invocation and reports simulated success")
    void testDryRunSkipsClient() {
        List<SearchDocumentEnvelope> docs = List.of(
                createSampleDoc(1L, SearchEntityType.JOB),
                createSampleDoc(2L, SearchEntityType.JOB)
        );

        BatchIndexResult result = batchIndexer.indexBatch(IndexFamily.JOB, docs, true);

        assertThat(result.getRequestedCount()).isEqualTo(2);
        assertThat(result.getIndexedCount()).isEqualTo(2);
        assertThat(result.getFailedCount()).isZero();
        assertThat(result.hasErrors()).isFalse();
        verifyNoInteractions(clientProvider);
    }

    @Test
    @DisplayName("When OpenSearch is disabled, fallback simulates indexing safely")
    void testDisabledOpenSearchFallback() {
        when(clientProvider.getIfAvailable()).thenReturn(null);
        when(properties.isEnabled()).thenReturn(false);

        List<SearchDocumentEnvelope> docs = List.of(createSampleDoc(10L, SearchEntityType.CANDIDATE));
        BatchIndexResult result = batchIndexer.indexBatch(IndexFamily.CANDIDATE, docs, false);

        assertThat(result.getRequestedCount()).isEqualTo(1);
        assertThat(result.getIndexedCount()).isEqualTo(1);
        assertThat(result.getFailedCount()).isZero();
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    @DisplayName("Bulk index success when all items succeed in OpenSearch")
    void testBulkIndexAllSuccess() throws Exception {
        when(properties.isEnabled()).thenReturn(true);
        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        BulkResponse bulkResponse = mock(BulkResponse.class);
        when(bulkResponse.errors()).thenReturn(false);
        when(openSearchClient.bulk(any(BulkRequest.class))).thenReturn(bulkResponse);

        List<SearchDocumentEnvelope> docs = List.of(
                createSampleDoc(101L, SearchEntityType.JOB),
                createSampleDoc(102L, SearchEntityType.JOB)
        );

        BatchIndexResult result = batchIndexer.indexBatch(IndexFamily.JOB, docs, false);

        assertThat(result.getRequestedCount()).isEqualTo(2);
        assertThat(result.getIndexedCount()).isEqualTo(2);
        assertThat(result.getFailedCount()).isZero();
        assertThat(result.hasErrors()).isFalse();

        ArgumentCaptor<BulkRequest> captor = ArgumentCaptor.forClass(BulkRequest.class);
        verify(openSearchClient).bulk(captor.capture());
        assertThat(captor.getValue().operations()).hasSize(2);
    }

    @Test
    @DisplayName("Bulk index partial failure tracks failed items individually without dropping whole batch")
    void testBulkIndexPartialFailure() throws Exception {
        when(properties.isEnabled()).thenReturn(true);
        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        BulkResponse bulkResponse = mock(BulkResponse.class);
        when(bulkResponse.errors()).thenReturn(true);

        BulkResponseItem successItem = mock(BulkResponseItem.class);
        when(successItem.error()).thenReturn(null);

        BulkResponseItem failedItem = mock(BulkResponseItem.class);
        ErrorCause errorCause = mock(ErrorCause.class);
        when(errorCause.reason()).thenReturn("version_conflict_engine_exception");
        when(errorCause.type()).thenReturn("version_conflict");
        when(failedItem.error()).thenReturn(errorCause);
        when(failedItem.id()).thenReturn("job:202");
        when(failedItem.status()).thenReturn(409);

        when(bulkResponse.items()).thenReturn(List.of(successItem, failedItem));
        when(openSearchClient.bulk(any(BulkRequest.class))).thenReturn(bulkResponse);

        List<SearchDocumentEnvelope> docs = List.of(
                createSampleDoc(201L, SearchEntityType.JOB),
                createSampleDoc(202L, SearchEntityType.JOB)
        );

        BatchIndexResult result = batchIndexer.indexBatch(IndexFamily.JOB, docs, false);

        assertThat(result.getRequestedCount()).isEqualTo(2);
        assertThat(result.getIndexedCount()).isEqualTo(1);
        assertThat(result.getFailedCount()).isEqualTo(1);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrorMessages()).hasSize(1);
        assertThat(result.getErrorMessages().get(0)).contains("job:202").contains("version_conflict");
    }

    @Test
    @DisplayName("Bulk index handles IOException gracefully as catastrophic batch failure")
    void testBulkIndexIOException() throws Exception {
        when(properties.isEnabled()).thenReturn(true);
        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);
        when(openSearchClient.bulk(any(BulkRequest.class))).thenThrow(new IOException("Connection reset by peer"));

        List<SearchDocumentEnvelope> docs = List.of(createSampleDoc(301L, SearchEntityType.COMPANY));

        BatchIndexResult result = batchIndexer.indexBatch(IndexFamily.COMPANY, docs, false);

        assertThat(result.getRequestedCount()).isEqualTo(1);
        assertThat(result.getIndexedCount()).isZero();
        assertThat(result.getFailedCount()).isEqualTo(1);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrorMessages().get(0)).contains("Connection reset by peer");
    }
}

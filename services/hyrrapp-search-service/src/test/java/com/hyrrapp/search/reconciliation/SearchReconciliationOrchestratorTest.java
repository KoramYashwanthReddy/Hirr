package com.hyrrapp.search.reconciliation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.search.backfill.HistoricalDataExtractor;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.GetResponse;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchReconciliationOrchestratorTest {

    @Mock
    private HistoricalDataExtractor<Object> jobExtractor;

    @Mock
    private ReconciliationCheckpointRepository checkpointRepository;

    @Mock
    private CanonicalIndexRegistry indexRegistry;

    @Mock
    private ObjectProvider<OpenSearchClient> clientProvider;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    @Mock
    private OpenSearchClient openSearchClient;

    private OpenSearchProperties openSearchProperties;
    private ReconciliationMetrics metrics;
    private SearchReconciliationOrchestrator orchestrator;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        openSearchProperties = new OpenSearchProperties();
        openSearchProperties.setEnabled(true);

        SimpleMeterRegistry simpleRegistry = new SimpleMeterRegistry();
        lenient().when(meterRegistryProvider.getIfAvailable()).thenReturn(simpleRegistry);
        metrics = new ReconciliationMetrics(meterRegistryProvider);

        lenient().when(jobExtractor.getSupportedFamily()).thenReturn(IndexFamily.JOB);

        orchestrator = new SearchReconciliationOrchestrator(
                Collections.singletonList(jobExtractor),
                checkpointRepository,
                indexRegistry,
                openSearchProperties,
                clientProvider,
                metrics
        );
    }

    @Test
    @DisplayName("Run reconciliation in dry-run mode detects missing document without mutating OpenSearch")
    void testReconcileMissingDocument_DryRun() throws Exception {
        Object record1 = new Object();
        when(jobExtractor.extractBatch(0L, 100)).thenReturn(Collections.singletonList(record1));
        when(jobExtractor.extractBatch(101L, 100)).thenReturn(Collections.emptyList());
        when(jobExtractor.extractId(record1)).thenReturn(101L);
        when(jobExtractor.isEligible(record1)).thenReturn(true);

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        // OpenSearch reports document not found
        GetResponse<JsonNode> notFoundResponse = mock(GetResponse.class);
        when(notFoundResponse.found()).thenReturn(false);
        when(openSearchClient.get(any(Function.class), eq(JsonNode.class))).thenReturn(notFoundResponse);

        ReconciliationBatchRequest request = ReconciliationBatchRequest.builder()
                .runId("test-run-001")
                .domain(IndexFamily.JOB)
                .dryRun(true)
                .batchSize(100)
                .build();

        ReconciliationExecutionReport report = orchestrator.runReconciliation(request);

        assertThat(report.getOverallStatus()).isEqualTo(ReconciliationRunState.COMPLETED);
        assertThat(report.isDryRun()).isTrue();
        assertThat(report.getTotalScanned()).isEqualTo(1);
        assertThat(report.getTotalDiscrepancies()).isEqualTo(1);
        assertThat(report.getTotalRepaired()).isEqualTo(0);

        DomainReconciliationReport domainReport = report.getDomainReports().get("JOB");
        assertThat(domainReport).isNotNull();
        assertThat(domainReport.getMissingCount()).isEqualTo(1);
        assertThat(domainReport.getRepairedCount()).isEqualTo(0);
        assertThat(domainReport.getDiscrepancyItems()).hasSize(1);

        DiscrepancyItem item = domainReport.getDiscrepancyItems().get(0);
        assertThat(item.getDiscrepancyType()).isEqualTo(DiscrepancyType.MISSING_DOCUMENT);
        assertThat(item.getIntendedAction()).isEqualTo(ReconciliationAction.INDEX_MISSING);
        assertThat(item.isRepaired()).isFalse();

        // Verify index mutation was NEVER called
        verify(openSearchClient, never()).index(any(Function.class));
    }

    @Test
    @DisplayName("Run reconciliation in repair mode repairs missing document by indexing into OpenSearch")
    void testReconcileMissingDocument_RepairMode() throws Exception {
        Object record1 = new Object();
        when(jobExtractor.extractBatch(0L, 50)).thenReturn(Collections.singletonList(record1));
        when(jobExtractor.extractBatch(102L, 50)).thenReturn(Collections.emptyList());
        when(jobExtractor.extractId(record1)).thenReturn(102L);
        when(jobExtractor.isEligible(record1)).thenReturn(true);

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job-102")
                .entityType(SearchEntityType.JOB)
                .companyId(10L)
                .build();
        when(jobExtractor.mapToDocument(record1)).thenReturn(envelope);

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        // OpenSearch reports document not found
        GetResponse<JsonNode> notFoundResponse = mock(GetResponse.class);
        when(notFoundResponse.found()).thenReturn(false);
        when(openSearchClient.get(any(Function.class), eq(JsonNode.class))).thenReturn(notFoundResponse);

        ReconciliationBatchRequest request = ReconciliationBatchRequest.builder()
                .runId("test-run-002")
                .domain(IndexFamily.JOB)
                .dryRun(false)
                .batchSize(50)
                .build();

        ReconciliationExecutionReport report = orchestrator.runReconciliation(request);

        assertThat(report.getOverallStatus()).isEqualTo(ReconciliationRunState.COMPLETED);
        assertThat(report.isDryRun()).isFalse();
        assertThat(report.getTotalScanned()).isEqualTo(1);
        assertThat(report.getTotalDiscrepancies()).isEqualTo(1);
        assertThat(report.getTotalRepaired()).isEqualTo(1);

        // Verify index mutation was executed
        verify(openSearchClient, times(1)).index(any(Function.class));
    }

    @Test
    @DisplayName("Detects ineligible document present in index and deletes it in repair mode")
    void testReconcileIneligibleDocument_DeletesInRepairMode() throws Exception {
        Object record1 = new Object();
        when(jobExtractor.extractBatch(0L, 50)).thenReturn(Collections.singletonList(record1));
        when(jobExtractor.extractBatch(103L, 50)).thenReturn(Collections.emptyList());
        when(jobExtractor.extractId(record1)).thenReturn(103L);
        when(jobExtractor.isEligible(record1)).thenReturn(false); // Ineligible!

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        // Document exists in OpenSearch
        GetResponse<JsonNode> foundResponse = mock(GetResponse.class);
        when(foundResponse.found()).thenReturn(true);
        when(openSearchClient.get(any(Function.class), eq(JsonNode.class))).thenReturn(foundResponse);

        ReconciliationBatchRequest request = ReconciliationBatchRequest.builder()
                .runId("test-run-003")
                .domain(IndexFamily.JOB)
                .dryRun(false)
                .batchSize(50)
                .build();

        ReconciliationExecutionReport report = orchestrator.runReconciliation(request);

        DomainReconciliationReport domainReport = report.getDomainReports().get("JOB");
        assertThat(domainReport.getIneligibleCount()).isEqualTo(1);
        assertThat(domainReport.getRepairedCount()).isEqualTo(1);

        DiscrepancyItem item = domainReport.getDiscrepancyItems().get(0);
        assertThat(item.getDiscrepancyType()).isEqualTo(DiscrepancyType.INELIGIBLE_DOCUMENT);
        assertThat(item.getIntendedAction()).isEqualTo(ReconciliationAction.DELETE_INELIGIBLE);
        assertThat(item.isRepaired()).isTrue();

        // Verify delete was called
        verify(openSearchClient, times(1)).delete(any(Function.class));
    }

    @Test
    @DisplayName("Up-to-date and eligible document is skipped without discrepancy")
    void testReconcileUpToDateDocument_Skipped() throws Exception {
        Object record1 = new Object();
        when(jobExtractor.extractBatch(0L, 50)).thenReturn(Collections.singletonList(record1));
        when(jobExtractor.extractBatch(104L, 50)).thenReturn(Collections.emptyList());
        when(jobExtractor.extractId(record1)).thenReturn(104L);
        when(jobExtractor.isEligible(record1)).thenReturn(true);

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        // Document exists in OpenSearch
        GetResponse<JsonNode> foundResponse = mock(GetResponse.class);
        when(foundResponse.found()).thenReturn(true);
        ObjectNode docNode = objectMapper.createObjectNode();
        ObjectNode attrs = docNode.putObject("attributes");
        attrs.put("version", 1L);
        when(foundResponse.source()).thenReturn(docNode);
        when(openSearchClient.get(any(Function.class), eq(JsonNode.class))).thenReturn(foundResponse);

        ReconciliationBatchRequest request = ReconciliationBatchRequest.builder()
                .runId("test-run-004")
                .domain(IndexFamily.JOB)
                .dryRun(false)
                .batchSize(50)
                .build();

        ReconciliationExecutionReport report = orchestrator.runReconciliation(request);

        DomainReconciliationReport domainReport = report.getDomainReports().get("JOB");
        assertThat(domainReport.getMissingCount()).isEqualTo(0);
        assertThat(domainReport.getSkippedCount()).isEqualTo(1);
        assertThat(domainReport.getDiscrepancyItems()).isEmpty();

        verify(openSearchClient, never()).index(any(Function.class));
        verify(openSearchClient, never()).delete(any(Function.class));
    }

    @Test
    @DisplayName("Reconciliation respects maxRecords bounded constraint")
    void testReconcileMaxRecordsConstraint() throws Exception {
        Object rec1 = new Object();
        when(jobExtractor.extractBatch(0L, 1)).thenReturn(Collections.singletonList(rec1));
        when(jobExtractor.extractId(rec1)).thenReturn(201L);
        when(jobExtractor.isEligible(rec1)).thenReturn(true);

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);
        GetResponse<JsonNode> foundResponse = mock(GetResponse.class);
        when(foundResponse.found()).thenReturn(true);
        when(openSearchClient.get(any(Function.class), eq(JsonNode.class))).thenReturn(foundResponse);

        ReconciliationBatchRequest request = ReconciliationBatchRequest.builder()
                .runId("test-run-005")
                .domain(IndexFamily.JOB)
                .dryRun(true)
                .batchSize(50)
                .maxRecords(1L)
                .build();

        ReconciliationExecutionReport report = orchestrator.runReconciliation(request);

        assertThat(report.getTotalScanned()).isEqualTo(1);
        verify(jobExtractor, times(1)).extractBatch(0L, 1);
    }
}

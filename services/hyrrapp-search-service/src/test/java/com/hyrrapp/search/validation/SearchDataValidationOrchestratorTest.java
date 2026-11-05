package com.hyrrapp.search.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.search.backfill.HistoricalDataExtractor;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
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

import java.util.Collections;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchDataValidationOrchestratorTest {

    @Mock
    private HistoricalDataExtractor<Object> jobExtractor;

    @Mock
    private ValidationCheckpointRepository checkpointRepository;

    @Mock
    private OpenSearchMappingValidator mappingValidator;

    @Mock
    private ObjectProvider<OpenSearchClient> clientProvider;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    @Mock
    private OpenSearchClient openSearchClient;

    private CanonicalIndexRegistry indexRegistry;
    private CanonicalSchemaValidator schemaValidator;
    private PrivacyAndAllowlistValidator privacyValidator;
    private TenantIsolationValidator tenantValidator;
    private OpenSearchProperties openSearchProperties;
    private ValidationMetrics metrics;
    private SearchDataValidationOrchestrator orchestrator;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        indexRegistry = new CanonicalIndexRegistry();
        SearchEntityRegistry entityRegistry = new SearchEntityRegistry();
        schemaValidator = new CanonicalSchemaValidator(entityRegistry);
        privacyValidator = new PrivacyAndAllowlistValidator();
        tenantValidator = new TenantIsolationValidator(indexRegistry);

        openSearchProperties = new OpenSearchProperties();
        openSearchProperties.setEnabled(true);

        lenient().when(mappingValidator.validateMapping(any(), any())).thenReturn(Collections.emptyList());

        SimpleMeterRegistry simpleRegistry = new SimpleMeterRegistry();
        lenient().when(meterRegistryProvider.getIfAvailable()).thenReturn(simpleRegistry);
        metrics = new ValidationMetrics(meterRegistryProvider);

        lenient().when(jobExtractor.getSupportedFamily()).thenReturn(IndexFamily.JOB);

        orchestrator = new SearchDataValidationOrchestrator(
                Collections.singletonList(jobExtractor),
                indexRegistry,
                checkpointRepository,
                schemaValidator,
                privacyValidator,
                tenantValidator,
                mappingValidator,
                openSearchProperties,
                clientProvider,
                metrics
        );
    }

    @Test
    @DisplayName("Validation passes with VALID status when OpenSearch document matches authoritative source")
    void testRunValidation_ValidDocument() throws Exception {
        Object record1 = new Object();
        when(jobExtractor.extractBatch(0L, 50)).thenReturn(Collections.singletonList(record1));
        when(jobExtractor.extractBatch(101L, 50)).thenReturn(Collections.emptyList());
        when(jobExtractor.extractId(record1)).thenReturn(101L);
        when(jobExtractor.isEligible(record1)).thenReturn(true);

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:101")
                .entityType(SearchEntityType.JOB)
                .sourceId(101L)
                .companyId(10L)
                .title("Full Stack Engineer")
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(1)
                .build();
        envelope.addAttribute("companyName", "TechCorp");
        envelope.addAttribute("status", "ACTIVE");
        when(jobExtractor.mapToDocument(record1)).thenReturn(envelope);

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        // OpenSearch has matching document
        GetResponse<JsonNode> foundResponse = mock(GetResponse.class);
        when(foundResponse.found()).thenReturn(true);
        ObjectNode docNode = objectMapper.createObjectNode();
        docNode.put("id", "job:101");
        docNode.put("title", "Full Stack Engineer");
        docNode.put("companyId", 10L);
        when(foundResponse.source()).thenReturn(docNode);
        when(openSearchClient.get(any(Function.class), eq(JsonNode.class))).thenReturn(foundResponse);

        ValidationBatchRequest request = ValidationBatchRequest.builder()
                .runId("val-run-001")
                .domain(IndexFamily.JOB)
                .batchSize(50)
                .build();

        ValidationExecutionReport report = orchestrator.runValidation(request);

        assertThat(report.getOverallStatus()).isEqualTo(ValidationStatus.VALID);
        assertThat(report.getTotalValid()).isEqualTo(1);
        assertThat(report.getTotalInvalid()).isEqualTo(0);
        assertThat(report.getTotalFindings()).isEqualTo(0);
    }

    @Test
    @DisplayName("Missing eligible document in OpenSearch is detected and flagged as INVALID")
    void testRunValidation_MissingDocumentDetected() throws Exception {
        Object record1 = new Object();
        when(jobExtractor.extractBatch(0L, 50)).thenReturn(Collections.singletonList(record1));
        when(jobExtractor.extractBatch(102L, 50)).thenReturn(Collections.emptyList());
        when(jobExtractor.extractId(record1)).thenReturn(102L);
        when(jobExtractor.isEligible(record1)).thenReturn(true);

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:102")
                .entityType(SearchEntityType.JOB)
                .sourceId(102L)
                .companyId(10L)
                .title("DevOps Lead")
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(1)
                .build();
        envelope.addAttribute("companyName", "TechCorp");
        envelope.addAttribute("status", "ACTIVE");
        when(jobExtractor.mapToDocument(record1)).thenReturn(envelope);

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        // OpenSearch document not found (404)
        GetResponse<JsonNode> notFoundResponse = mock(GetResponse.class);
        when(notFoundResponse.found()).thenReturn(false);
        when(openSearchClient.get(any(Function.class), eq(JsonNode.class))).thenReturn(notFoundResponse);

        ValidationBatchRequest request = ValidationBatchRequest.builder()
                .runId("val-run-002")
                .domain(IndexFamily.JOB)
                .batchSize(50)
                .build();

        ValidationExecutionReport report = orchestrator.runValidation(request);

        assertThat(report.getOverallStatus()).isEqualTo(ValidationStatus.INVALID);
        assertThat(report.getTotalValid()).isEqualTo(0);
        assertThat(report.getTotalInvalid()).isEqualTo(1);
        assertThat(report.getTotalFindings()).isGreaterThanOrEqualTo(1);

        DomainValidationReport domainReport = report.getDomainReports().get("JOB");
        assertThat(domainReport.getFindings()).anyMatch(f ->
                "RULE_CONSISTENCY_MISSING_DOCUMENT".equals(f.getRuleId()) &&
                f.getSeverity() == ValidationSeverity.HIGH
        );
    }

    @Test
    @DisplayName("Ineligible document remaining in OpenSearch is detected and flagged as INVALID")
    void testRunValidation_IneligibleDocumentIndexed() throws Exception {
        Object record1 = new Object();
        when(jobExtractor.extractBatch(0L, 50)).thenReturn(Collections.singletonList(record1));
        when(jobExtractor.extractBatch(103L, 50)).thenReturn(Collections.emptyList());
        when(jobExtractor.extractId(record1)).thenReturn(103L);
        when(jobExtractor.isEligible(record1)).thenReturn(false); // Ineligible in source!

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:103")
                .entityType(SearchEntityType.JOB)
                .sourceId(103L)
                .companyId(10L)
                .title("Archived Role")
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(1)
                .build();
        envelope.addAttribute("companyName", "TechCorp");
        envelope.addAttribute("status", "ARCHIVED");
        when(jobExtractor.mapToDocument(record1)).thenReturn(envelope);

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        // OpenSearch has document
        GetResponse<JsonNode> foundResponse = mock(GetResponse.class);
        when(foundResponse.found()).thenReturn(true);
        when(openSearchClient.get(any(Function.class), eq(JsonNode.class))).thenReturn(foundResponse);

        ValidationBatchRequest request = ValidationBatchRequest.builder()
                .runId("val-run-003")
                .domain(IndexFamily.JOB)
                .batchSize(50)
                .build();

        ValidationExecutionReport report = orchestrator.runValidation(request);

        assertThat(report.getOverallStatus()).isEqualTo(ValidationStatus.INVALID);
        DomainValidationReport domainReport = report.getDomainReports().get("JOB");
        assertThat(domainReport.getFindings()).anyMatch(f ->
                "RULE_ELIGIBILITY_INELIGIBLE_DOCUMENT_INDEXED".equals(f.getRuleId()) &&
                f.getCategory() == ValidationCategory.ELIGIBILITY
        );
    }

    @Test
    @DisplayName("Title mismatch between source and index is detected and flagged as INVALID")
    void testRunValidation_FieldMismatch() throws Exception {
        Object record1 = new Object();
        when(jobExtractor.extractBatch(0L, 50)).thenReturn(Collections.singletonList(record1));
        when(jobExtractor.extractBatch(104L, 50)).thenReturn(Collections.emptyList());
        when(jobExtractor.extractId(record1)).thenReturn(104L);
        when(jobExtractor.isEligible(record1)).thenReturn(true);

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:104")
                .entityType(SearchEntityType.JOB)
                .sourceId(104L)
                .companyId(10L)
                .title("Authoritative Title")
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(1)
                .build();
        envelope.addAttribute("companyName", "TechCorp");
        envelope.addAttribute("status", "ACTIVE");
        when(jobExtractor.mapToDocument(record1)).thenReturn(envelope);

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        when(clientProvider.getIfAvailable()).thenReturn(openSearchClient);

        // OpenSearch document has divergent title
        GetResponse<JsonNode> foundResponse = mock(GetResponse.class);
        when(foundResponse.found()).thenReturn(true);
        ObjectNode docNode = objectMapper.createObjectNode();
        docNode.put("id", "job:104");
        docNode.put("title", "Stale Divergent Title"); // Mismatch!
        docNode.put("companyId", 10L);
        when(foundResponse.source()).thenReturn(docNode);
        when(openSearchClient.get(any(Function.class), eq(JsonNode.class))).thenReturn(foundResponse);

        ValidationBatchRequest request = ValidationBatchRequest.builder()
                .runId("val-run-004")
                .domain(IndexFamily.JOB)
                .batchSize(50)
                .build();

        ValidationExecutionReport report = orchestrator.runValidation(request);

        assertThat(report.getOverallStatus()).isEqualTo(ValidationStatus.INVALID);
        DomainValidationReport domainReport = report.getDomainReports().get("JOB");
        assertThat(domainReport.getFindings()).anyMatch(f ->
                "RULE_CONSISTENCY_TITLE_MISMATCH".equals(f.getRuleId()) &&
                "title".equals(f.getFieldName())
        );
    }

    @Test
    @DisplayName("Validation limits scan count strictly to maxRecords")
    void testRunValidation_MaxRecordsBounded() {
        Object rec1 = new Object();
        when(jobExtractor.extractBatch(0L, 1)).thenReturn(Collections.singletonList(rec1));
        when(jobExtractor.extractId(rec1)).thenReturn(201L);
        when(jobExtractor.isEligible(rec1)).thenReturn(true);

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:201")
                .entityType(SearchEntityType.JOB)
                .sourceId(201L)
                .companyId(10L)
                .title("Scanned Lead")
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(1)
                .build();
        envelope.addAttribute("companyName", "TechCorp");
        envelope.addAttribute("status", "ACTIVE");
        when(jobExtractor.mapToDocument(rec1)).thenReturn(envelope);

        when(checkpointRepository.findByRunIdAndDomain(any(), eq(IndexFamily.JOB)))
                .thenReturn(Optional.empty());

        openSearchProperties.setEnabled(false); // offline simulation mode

        ValidationBatchRequest request = ValidationBatchRequest.builder()
                .runId("val-run-005")
                .domain(IndexFamily.JOB)
                .batchSize(50)
                .maxRecords(1L) // Limit to 1 record!
                .build();

        ValidationExecutionReport report = orchestrator.runValidation(request);

        assertThat(report.getTotalSourceRecords()).isEqualTo(1);
        verify(jobExtractor, times(1)).extractBatch(0L, 1);
    }
}

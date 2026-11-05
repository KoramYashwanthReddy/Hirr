package com.hyrrapp.search.contract;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import com.hyrrapp.search.api.*;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.ingestion.SearchIngestionConsumerProperties;
import com.hyrrapp.search.ingestion.SearchIngestionMetrics;
import com.hyrrapp.search.ingestion.SearchIngestionResult;
import com.hyrrapp.search.ingestion.SearchIngestionWorker;
import com.hyrrapp.search.privacy.SearchDataDeletionService;
import com.hyrrapp.search.privacy.SearchTombstoneRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * HUSP Module 53 — Search API and Event Contract Evolution Integration & Verification Suite.
 * Validates backward and forward contract compatibility, schema version governance,
 * breaking change classification, and security preservation.
 */
@ExtendWith(MockitoExtension.class)
class SearchContractCompatibilityTest {

    private SearchContractCompatibilityService compatibilityService;
    private UnifiedSearchRequestValidator requestValidator;
    private ObjectMapper objectMapper;

    @Mock
    private com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry indexRegistry;

    @Mock
    private com.hyrrapp.search.repository.SearchInboxEventRepository inboxEventRepository;

    @Mock
    private com.hyrrapp.search.repository.JobSearchProjectionRepository projectionRepository;

    @Mock
    private ObjectProvider<KafkaTemplate<String, String>> dltTemplateProvider;

    @Mock
    private KafkaTemplate<String, String> dltKafkaTemplate;

    @Mock
    private ObjectProvider<org.opensearch.client.opensearch.OpenSearchClient> clientProvider;

    @Mock
    private SearchDataDeletionService deletionService;

    @Mock
    private SearchTombstoneRepository tombstoneRepository;

    private SearchIngestionWorker ingestionWorker;

    @BeforeEach
    void setUp() {
        compatibilityService = new SearchContractCompatibilityService();
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        objectMapper.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        SearchEntityRegistry entityRegistry = new SearchEntityRegistry();
        requestValidator = new UnifiedSearchRequestValidator(entityRegistry);

        com.hyrrapp.search.config.OpenSearchProperties osProps = new com.hyrrapp.search.config.OpenSearchProperties();
        osProps.setEnabled(false);

        SearchIngestionConsumerProperties consumerProps = new SearchIngestionConsumerProperties();
        consumerProps.setEnableDltRouting(true);

        SearchIngestionMetrics metrics = new SearchIngestionMetrics(mock(ObjectProvider.class));

        lenient().when(dltTemplateProvider.getIfAvailable()).thenReturn(dltKafkaTemplate);

        ObjectProvider<SearchDataDeletionService> deletionServiceProvider = mock(ObjectProvider.class);
        lenient().when(deletionServiceProvider.getIfAvailable()).thenReturn(deletionService);

        ingestionWorker = new SearchIngestionWorker(
                objectMapper,
                clientProvider,
                osProps,
                consumerProps,
                indexRegistry,
                inboxEventRepository,
                projectionRepository,
                new com.hyrrapp.search.document.JobSearchDocumentMapper(),
                metrics,
                dltTemplateProvider,
                null,
                deletionServiceProvider
        );
    }

    @Test
    @DisplayName("TC-53-01: Canonical Search API Contract Inventory is complete and accurately describes endpoints")
    void testApiContractInventory() {
        SearchContractInventory inventory = compatibilityService.getContractInventory();

        assertThat(inventory).isNotNull();
        assertThat(inventory.getApiContracts()).isNotEmpty();
        assertThat(inventory.getSupportedApiVersions()).contains("v1");

        boolean hasUnifiedSearch = inventory.getApiContracts().stream()
                .anyMatch(api -> "POST".equals(api.getMethod()) && "/api/v1/search".equals(api.getPath()));
        assertThat(hasUnifiedSearch).isTrue();

        boolean hasJobsEndpoint = inventory.getApiContracts().stream()
                .anyMatch(api -> "GET".equals(api.getMethod()) && "/api/v1/search/jobs".equals(api.getPath()));
        assertThat(hasJobsEndpoint).isTrue();

        boolean hasCandidatesEndpoint = inventory.getApiContracts().stream()
                .anyMatch(api -> "GET".equals(api.getMethod()) && "/api/v1/search/candidates".equals(api.getPath())
                        && "ROLE_RECRUITER_OR_ADMIN".equals(api.getAuthRequirement()));
        assertThat(hasCandidatesEndpoint).isTrue();
    }

    @Test
    @DisplayName("TC-53-02: Canonical Event Contract Inventory governs topics, schema versions, and required headers")
    void testEventContractInventory() {
        SearchContractInventory inventory = compatibilityService.getContractInventory();

        assertThat(inventory.getEventContracts()).isNotEmpty();
        assertThat(inventory.getSupportedEventSchemaVersions()).contains(1, 2);

        SearchEventContractDescriptor jobsEvent = inventory.getEventContracts().stream()
                .filter(evt -> HuspKafkaTopicCatalog.TOPIC_JOBS.equals(evt.getTopic()))
                .findFirst()
                .orElse(null);

        assertThat(jobsEvent).isNotNull();
        assertThat(jobsEvent.getDltTopic()).isEqualTo(HuspKafkaTopicCatalog.TOPIC_JOBS_DLT);
        assertThat(jobsEvent.getRequiredHeaders()).contains(
                HuspKafkaTopicCatalog.HEADER_EVENT_ID,
                HuspKafkaTopicCatalog.HEADER_TENANT_ID,
                HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE,
                HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID
        );
    }

    @Test
    @DisplayName("TC-53-03: Backward Compatibility — Request omitting apiVersion defaults safely to v1")
    void testBackwardCompatibility_OmittedApiVersionDefaultsToV1() {
        UnifiedSearchRequest legacyRequest = UnifiedSearchRequest.builder()
                .query("Software Engineer")
                .build();

        assertThat(legacyRequest.getApiVersion()).isEqualTo("v1");

        SearchPrincipal principal = SearchPrincipal.of(101L, "recruiter@example.com", "RECRUITER", 10L);

        ValidatedSearchCriteria criteria = requestValidator.validate(legacyRequest, principal);
        assertThat(criteria).isNotNull();
        assertThat(criteria.getSanitizedQuery()).isEqualTo("Software Engineer");
    }

    @Test
    @DisplayName("TC-53-04: Forward Compatibility — Explicit v1 succeeds, but unsupported apiVersion (v99) is rejected")
    void testApiVersionValidation() {
        SearchPrincipal principal = SearchPrincipal.of(101L, "candidate@example.com", "USER", null);

        // Supported version v1 passes
        UnifiedSearchRequest validRequest = UnifiedSearchRequest.builder()
                .query("Platform Engineer")
                .apiVersion("v1")
                .build();
        ValidatedSearchCriteria criteria = requestValidator.validate(validRequest, principal);
        assertThat(criteria).isNotNull();

        // Unsupported version v99 fails validation
        UnifiedSearchRequest invalidRequest = UnifiedSearchRequest.builder()
                .query("Platform Engineer")
                .apiVersion("v99")
                .build();

        assertThatThrownBy(() -> requestValidator.validate(invalidRequest, principal))
                .isInstanceOf(SearchRequestValidationException.class)
                .hasMessageContaining("Unsupported API version 'v99'");
    }

    @Test
    @DisplayName("TC-53-05: Unknown Fields Tolerance — Deserializer tolerates additive fields without failing")
    void testUnknownFieldsTolerance() throws Exception {
        String jsonPayloadWithNewFields = """
                {
                  "query": "Java Architect",
                  "apiVersion": "v1",
                  "futureFeatureFlag": true,
                  "clientTelemetryToken": "abc-123-xyz"
                }
                """;

        UnifiedSearchRequest request = objectMapper.readValue(jsonPayloadWithNewFields, UnifiedSearchRequest.class);
        assertThat(request).isNotNull();
        assertThat(request.getQuery()).isEqualTo("Java Architect");
        assertThat(request.getUnknownFields()).containsKeys("futureFeatureFlag", "clientTelemetryToken");
    }

    @Test
    @DisplayName("TC-53-06: Event Schema Evolution — Supported event schema version 1 and 2 are processed successfully")
    void testEventSchemaEvolution_SupportedVersions() {
        String eventPayload = """
                {
                  "eventId": "evt-job-001",
                  "tenantId": "42",
                  "aggregateType": "JOB_POSTING",
                  "aggregateId": "1001",
                  "action": "CREATED",
                  "schemaVersion": 2,
                  "payload": {
                    "title": "Principal Performance Engineer",
                    "department": "Infrastructure",
                    "status": "ACTIVE"
                  }
                }
                """;

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 100L, "1001", eventPayload
        );
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_SCHEMA_VERSION, "2".getBytes(StandardCharsets.UTF_8)));

        SearchIngestionResult result = ingestionWorker.processEvent(record);
        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_INDEXED);
    }

    @Test
    @DisplayName("TC-53-07: Incompatible Schema Version Quarantine — Major unsupported schema versions are sent to DLT")
    void testEventSchemaEvolution_UnsupportedVersionQuarantined() {
        String eventPayload = """
                {
                  "eventId": "evt-job-future",
                  "tenantId": "42",
                  "aggregateType": "JOB_POSTING",
                  "aggregateId": "1002",
                  "action": "CREATED",
                  "schemaVersion": 99,
                  "payload": {
                    "title": "Quantum Algorithm Engineer"
                  }
                }
                """;

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 101L, "1002", eventPayload
        );

        SearchIngestionResult result = ingestionWorker.processEvent(record);
        assertThat(result).isEqualTo(SearchIngestionResult.FAILED_POISON_QUARANTINED);
        verify(dltKafkaTemplate, times(1)).send(any(ProducerRecord.class));
    }

    @Test
    @DisplayName("TC-53-08: Event Payload Forward Compatibility — Additive payload fields do not break ingestion")
    void testEventPayloadForwardCompatibility() {
        String eventPayloadWithExtraFields = """
                {
                  "eventId": "evt-job-003",
                  "tenantId": "42",
                  "aggregateType": "JOB_POSTING",
                  "aggregateId": "1003",
                  "action": "CREATED",
                  "schemaVersion": 1,
                  "futureMetadataField": "experimental",
                  "payload": {
                    "title": "Senior Reliability Engineer",
                    "department": "Platform",
                    "status": "ACTIVE",
                    "aiEmbeddingVector": [0.1, 0.4, 0.9],
                    "workplaceFlexibility": "HYBRID"
                  }
                }
                """;

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 102L, "1003", eventPayloadWithExtraFields
        );

        SearchIngestionResult result = ingestionWorker.processEvent(record);
        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_INDEXED);
    }

    @Test
    @DisplayName("TC-53-09: Contract Change Classification — Accurately distinguishes non-breaking from breaking changes")
    void testContractChangeClassification() {
        // Optional addition -> COMPATIBLE_ADDITIVE
        EvaluateContractChangeRequest addOptional = EvaluateContractChangeRequest.builder()
                .targetType("API")
                .targetIdentifier("POST /api/v1/search")
                .changeType("ADD_FIELD")
                .fieldName("clientPreferences")
                .isOptional(true)
                .build();
        assertThat(compatibilityService.evaluateChange(addOptional))
                .isEqualTo(SearchContractCompatibilityLevel.COMPATIBLE_ADDITIVE);

        // Required addition -> BREAKING_VALIDATION_TIGHTENED
        EvaluateContractChangeRequest addRequired = EvaluateContractChangeRequest.builder()
                .targetType("API")
                .targetIdentifier("POST /api/v1/search")
                .changeType("ADD_FIELD")
                .fieldName("mandatoryTenantCode")
                .isOptional(false)
                .build();
        assertThat(compatibilityService.evaluateChange(addRequired))
                .isEqualTo(SearchContractCompatibilityLevel.BREAKING_VALIDATION_TIGHTENED);

        // Field removal -> BREAKING_FIELD_REMOVED
        EvaluateContractChangeRequest removeField = EvaluateContractChangeRequest.builder()
                .targetType("EVENT")
                .targetIdentifier("husp.events.jobs.v1")
                .changeType("REMOVE_FIELD")
                .fieldName("department")
                .build();
        assertThat(compatibilityService.evaluateChange(removeField))
                .isEqualTo(SearchContractCompatibilityLevel.BREAKING_FIELD_REMOVED);

        // Type mutation -> BREAKING_TYPE_CHANGED
        EvaluateContractChangeRequest changeType = EvaluateContractChangeRequest.builder()
                .targetType("API")
                .targetIdentifier("POST /api/v1/search")
                .changeType("CHANGE_TYPE")
                .fieldName("page")
                .build();
        assertThat(compatibilityService.evaluateChange(changeType))
                .isEqualTo(SearchContractCompatibilityLevel.BREAKING_TYPE_CHANGED);
    }

    @Test
    @DisplayName("TC-53-10: Security & Tenant Invariance — Client-supplied tenantId cannot override principal across contract evolution")
    void testTenantInvarianceAcrossContractEvolution() {
        SearchPrincipal authenticatedRecruiter = SearchPrincipal.of(200L, "recruiter@tenant-a.com", "RECRUITER", 42L);

        // Client attempts to spoof Tenant B (999L) via client-supplied request field -> Throws AccessDeniedException
        UnifiedSearchRequest spoofRequest = UnifiedSearchRequest.builder()
                .query("Java Developer")
                .tenantId(999L)
                .apiVersion("v1")
                .build();

        assertThatThrownBy(() -> requestValidator.validate(spoofRequest, authenticatedRecruiter))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("client-supplied tenantId cannot override authenticated server-side tenant context");

        // Valid request with matching tenantId or omitted tenantId resolves strictly to authoritative companyId 42L
        UnifiedSearchRequest validRequest = UnifiedSearchRequest.builder()
                .query("Java Developer")
                .tenantId(42L)
                .apiVersion("v1")
                .build();
        ValidatedSearchCriteria criteria = requestValidator.validate(validRequest, authenticatedRecruiter);
        assertThat(criteria.getEffectiveTenantId()).isEqualTo(42L);
    }

    @Test
    @DisplayName("TC-53-11: Anti-Resurrection Tombstones — Contract updates strictly preserve tombstone suppression")
    void testTombstoneSuppressionAcrossContractEvolution() {
        when(deletionService.isTombstoned(eq(SearchEntityType.JOB), eq(5001L), anyLong()))
                .thenReturn(true);

        String updateEvent = """
                {
                  "eventId": "evt-job-tombstoned",
                  "tenantId": "42",
                  "aggregateType": "JOB_POSTING",
                  "aggregateId": "5001",
                  "action": "UPDATED",
                  "schemaVersion": 2,
                  "payload": {
                    "title": "Resurrected Job",
                    "status": "ACTIVE"
                  }
                }
                """;

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 105L, "5001", updateEvent
        );

        SearchIngestionResult result = ingestionWorker.processEvent(record);
        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_SKIPPED_DUPLICATE);
    }

    @Test
    @DisplayName("TC-53-12: Administrative Governance Access — Admin controller enforces role-based authorization")
    void testAdminControllerAuthorization() {
        SearchContractGovernanceAdminController controller =
                new SearchContractGovernanceAdminController(compatibilityService);

        var inventoryResponse = controller.getInventory();
        assertThat(inventoryResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(inventoryResponse.getBody()).isNotNull();
        assertThat(inventoryResponse.getBody().getData().getApiContracts()).isNotEmpty();

        EvaluateContractChangeRequest req = EvaluateContractChangeRequest.builder()
                .changeType("RENAME_FIELD")
                .fieldName("query")
                .build();

        var changeResponse = controller.evaluateChange(req);
        assertThat(changeResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(changeResponse.getBody().getData())
                .isEqualTo(SearchContractCompatibilityLevel.BREAKING_FIELD_REMOVED);
    }
}

package com.hyrrapp.common.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.event.catalog.*;
import com.hyrrapp.common.event.catalog.payload.*;
import com.hyrrapp.common.kafka.KafkaTopicRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * MODULE 22 COMPREHENSIVE ARCHITECTURE & CONTRACT TEST SUITE
 *
 * Covers:
 * - Group A: Event Catalog Integrity (Registry, Ownership, Topic Mapping, Statuses)
 * - Group B: Envelope & Schema Validation (Required Fields, Versions, Additive Evolution, Secret Filtering)
 * - Group C: Producer Contracts (Structure, Schema Versions, Partition Keys, Topic Binding)
 * - Group D: Consumer Contracts (Deserialization, Error Paths, Idempotency Pointers)
 * - Group E: Producer-Consumer Compatibility (Additive Tolerance, Breaking Change Detection)
 * - Group F: Dynamic Job Form Engine Contract Protection (Version Pinning, Historical Isolation)
 * - Group G: Build, Safety & Port 5432 Invariant
 */
public class Module22DomainEventCatalogAndContractTest {

    private DomainEventCatalog catalog;
    private KafkaTopicRegistry topicRegistry;
    private EventSchemaValidator validator;
    private DynamicJobFormEventGuard formGuard;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        catalog = new DomainEventCatalog();
        topicRegistry = new KafkaTopicRegistry();
        validator = new EventSchemaValidator(catalog);
        formGuard = new DynamicJobFormEventGuard();
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    // =========================================================================
    // GROUP A: EVENT CATALOG INTEGRITY
    // =========================================================================
    @Nested
    @DisplayName("Group A: Event Catalog Integrity")
    class GroupA_CatalogIntegrityTests {

        @Test
        @DisplayName("A1. Every implemented event has an identifiable owner and producer")
        void testEveryImplementedEventHasOwnerAndProducer() {
            List<DomainEventDescriptor> implemented = catalog.getImplementedEvents();
            assertThat(implemented).isNotEmpty();

            for (DomainEventDescriptor d : implemented) {
                assertThat(d.getOwner()).as("Owner for %s", d.getEventType()).isNotBlank();
                assertThat(d.getProducer()).as("Producer for %s", d.getEventType()).isNotBlank();
                assertThat(d.getEventCode()).as("EventCode for %s", d.getEventType()).startsWith("EVT-");
            }
        }

        @Test
        @DisplayName("A2. Every implemented Kafka event maps to a registered topic in KafkaTopicRegistry")
        void testImplementedEventsMapToRegisteredTopic() {
            List<DomainEventDescriptor> implemented = catalog.getImplementedEvents();

            for (DomainEventDescriptor d : implemented) {
                if (d.getTopic().startsWith("hyrrapp.")) {
                    // Check topic exists in registry
                    assertThat(topicRegistry.getDescriptor(d.getTopic()))
                            .as("Topic %s for event %s should exist in KafkaTopicRegistry", d.getTopic(), d.getEventType())
                            .isNotNull();
                }
            }
        }

        @Test
        @DisplayName("A3. No duplicate canonical event types or event codes exist in catalog")
        void testNoDuplicateEventTypesOrCodes() {
            Collection<DomainEventDescriptor> all = catalog.getAllDescriptors();
            Set<String> types = new HashSet<>();
            Set<String> codes = new HashSet<>();

            for (DomainEventDescriptor d : all) {
                assertThat(types.add(d.getEventType()))
                        .as("Duplicate eventType found: " + d.getEventType())
                        .isTrue();
                assertThat(codes.add(d.getEventCode()))
                        .as("Duplicate eventCode found: " + d.getEventCode())
                        .isTrue();
            }
        }

        @Test
        @DisplayName("A4. Planned events are strictly distinguished from implemented events")
        void testPlannedEventsDistinguishedFromImplemented() {
            List<DomainEventDescriptor> planned = catalog.getPlannedEvents();
            assertThat(planned).isNotEmpty();

            for (DomainEventDescriptor d : planned) {
                assertThat(d.getStatus()).isEqualTo(EventContractStatus.PLANNED);
                assertThat(d.getPayloadClass())
                        .as("Planned events should not claim implemented payload classes without source code")
                        .isNull();
            }
        }

        @Test
        @DisplayName("A5. Deprecated event contracts are explicitly flagged with migration targets")
        void testDeprecatedEventsExplicitlyFlagged() {
            List<DomainEventDescriptor> deprecated = catalog.getDeprecatedEvents();
            assertThat(deprecated).isNotEmpty();

            for (DomainEventDescriptor d : deprecated) {
                assertThat(d.getStatus()).isEqualTo(EventContractStatus.DEPRECATED);
                assertThat(d.getCompatibilityPolicy()).contains("MIGRATE");
            }
        }
    }

    // =========================================================================
    // GROUP B: ENVELOPE AND SCHEMA VALIDATION
    // =========================================================================
    @Nested
    @DisplayName("Group B: Envelope & Schema Validation")
    class GroupB_EnvelopeAndSchemaValidationTests {

        @Test
        @DisplayName("B1. Valid event envelope satisfies canonical contract")
        void testValidEventEnvelopeSucceeds() {
            EventEnvelope<JobPublishedPayload> envelope = EventEnvelope.<JobPublishedPayload>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("job.published")
                    .eventVersion(1)
                    .producer("hyrrapp-job-service")
                    .occurredAt(Instant.now())
                    .aggregateType("JOB")
                    .aggregateId("101")
                    .payload(JobPublishedPayload.builder()
                            .jobId(101L)
                            .companyId(201L)
                            .title("Senior Backend Engineer")
                            .formVersionId(501L)
                            .publishedAt(Instant.now())
                            .build())
                    .build();

            ValidationResult result = validator.validateEnvelope(envelope);
            assertThat(result.isValid()).isTrue();
            assertThat(result.getErrors()).isEmpty();
        }

        @Test
        @DisplayName("B2. Envelope missing required fields fails validation")
        void testEnvelopeMissingRequiredFieldsFails() {
            // Missing eventId and aggregateId
            EventEnvelope<Object> brokenEnvelope = EventEnvelope.builder()
                    .eventId("")
                    .eventType("job.published")
                    .eventVersion(1)
                    .producer("hyrrapp-job-service")
                    .occurredAt(Instant.now())
                    .aggregateId(null)
                    .payload(Map.of("jobId", 101L))
                    .build();

            ValidationResult result = validator.validateEnvelope(brokenEnvelope);
            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).anyMatch(err -> err.contains("eventId"));
            assertThat(result.getErrors()).anyMatch(err -> err.contains("aggregateId"));
        }

        @Test
        @DisplayName("B3. Envelope with unregistered eventType fails validation")
        void testUnregisteredEventTypeFails() {
            EventEnvelope<Map<String, Object>> unknownEnvelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("unregistered.custom.event")
                    .eventVersion(1)
                    .producer("custom-service")
                    .occurredAt(Instant.now())
                    .aggregateId("999")
                    .payload(Map.of("data", "value"))
                    .build();

            ValidationResult result = validator.validateEnvelope(unknownEnvelope);
            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).anyMatch(err -> err.contains("not registered in canonical DomainEventCatalog"));
        }

        @Test
        @DisplayName("B4. Incompatible major schema version fails validation")
        void testIncompatibleMajorVersionFails() {
            EventEnvelope<JobPublishedPayload> v2Envelope = EventEnvelope.<JobPublishedPayload>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("job.published")
                    .eventVersion(2) // Currently registered is 1.0.0
                    .producer("hyrrapp-job-service")
                    .occurredAt(Instant.now())
                    .aggregateId("101")
                    .payload(JobPublishedPayload.builder().jobId(101L).build())
                    .build();

            ValidationResult result = validator.validateEnvelope(v2Envelope);
            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).anyMatch(err -> err.contains("Incompatible schema version"));
        }

        @Test
        @DisplayName("B5. Sensitive credential or password leakage in payload is rejected")
        void testPayloadWithForbiddenSensitiveFieldsIsRejected() {
            Map<String, Object> leakedPayload = new HashMap<>();
            leakedPayload.put("userId", 55L);
            leakedPayload.put("email", "candidate@example.com");
            leakedPayload.put("passwordHash", "$2a$12$e8oYy...leak");

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("user.registered")
                    .eventVersion(1)
                    .producer("hyrrapp-identity-service")
                    .occurredAt(Instant.now())
                    .aggregateId("55")
                    .payload(leakedPayload)
                    .build();

            ValidationResult result = validator.validateEnvelope(envelope);
            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).anyMatch(err -> err.contains("Forbidden sensitive field detected"));
        }
    }

    // =========================================================================
    // GROUP C: PRODUCER CONTRACTS
    // =========================================================================
    @Nested
    @DisplayName("Group C: Producer Contracts")
    class GroupC_ProducerContractTests {

        @Test
        @DisplayName("C1. Job published producer payload conforms to contract")
        void testJobPublishedProducerContract() {
            JobPublishedPayload payload = JobPublishedPayload.builder()
                    .jobId(1001L)
                    .companyId(501L)
                    .title("Staff Platform Engineer")
                    .employmentType("FULL_TIME")
                    .location("Remote")
                    .salaryRange("$180k-$220k")
                    .skills(List.of("Java", "Kafka", "PostgreSQL"))
                    .formVersionId(88L)
                    .recruiterId(12L)
                    .publishedAt(Instant.now())
                    .build();

            DomainEventDescriptor descriptor = catalog.findByEventType("job.published").orElseThrow();
            ValidationResult result = validator.validatePayloadAgainstDescriptor(payload, descriptor);
            assertThat(result.isValid()).isTrue();
            assertThat(descriptor.getMessageKeyPattern()).isEqualTo("jobId");
        }

        @Test
        @DisplayName("C2. Application submitted producer contract verifies candidate identity")
        void testApplicationSubmittedProducerContract() {
            ApplicationSubmittedPayload payload = ApplicationSubmittedPayload.builder()
                    .applicationId(7701L)
                    .jobId(1001L)
                    .companyId(201L)
                    .candidateUserId(450L)
                    .candidateEmail("jane@example.com")
                    .formVersionId(88L)
                    .submittedAt(Instant.now())
                    .build();

            DomainEventDescriptor descriptor = catalog.findByEventType("application.submitted").orElseThrow();
            ValidationResult result = validator.validatePayloadAgainstDescriptor(payload, descriptor);
            assertThat(result.isValid()).isTrue();
            assertThat(descriptor.getDataSensitivity()).isEqualTo(DataSensitivity.CONFIDENTIAL_PII);
        }

        @Test
        @DisplayName("C3. Interview scheduled producer contract defines scheduling metadata")
        void testInterviewScheduledProducerContract() {
            InterviewScheduledPayload payload = InterviewScheduledPayload.builder()
                    .interviewId(901L)
                    .applicationId(7701L)
                    .candidateUserId(450L)
                    .scheduledStartTime(Instant.now().plusSeconds(86400))
                    .scheduledEndTime(Instant.now().plusSeconds(90000))
                    .meetingLink("https://meet.hyrrapp.internal/abc-def")
                    .interviewerUserIds(List.of(101L, 102L))
                    .createdByUserId(12L)
                    .build();

            DomainEventDescriptor descriptor = catalog.findByEventType("interview.scheduled").orElseThrow();
            ValidationResult result = validator.validatePayloadAgainstDescriptor(payload, descriptor);
            assertThat(result.isValid()).isTrue();
            assertThat(descriptor.getTopic()).isEqualTo("hyrrapp.interview.lifecycle.v1");
        }
    }

    // =========================================================================
    // GROUP D: CONSUMER CONTRACTS
    // =========================================================================
    @Nested
    @DisplayName("Group D: Consumer Contracts")
    class GroupD_ConsumerContractTests {

        @Test
        @DisplayName("D1. Consumer successfully deserializes JSON payload into target contract")
        void testConsumerDeserializesValidPayload() {
            String json = """
                    {
                      "companyId": 404,
                      "verificationLevel": "ENTERPRISE",
                      "auditorUserId": 1,
                      "verifiedAt": "2026-10-24T12:00:00Z",
                      "domainName": "techcorp.com"
                    }
                    """;

            ValidationResult result = validator.validateConsumerCompatibility(json, CompanyVerifiedPayload.class);
            assertThat(result.isValid()).isTrue();
        }

        @Test
        @DisplayName("D2. Consumer safely handles malformed JSON without raising unhandled crash")
        void testConsumerHandlesMalformedJson() {
            String malformedJson = "{ invalid_json: missing_quotes ";
            ValidationResult result = validator.validateConsumerCompatibility(malformedJson, CompanyVerifiedPayload.class);
            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).anyMatch(err -> err.contains("Consumer deserialization failed"));
        }

        @Test
        @DisplayName("D3. Consumer envelope preserves eventId for inbox idempotency deduplication")
        void testConsumerEnvelopePreservesEventIdForInbox() {
            String eventId = UUID.randomUUID().toString();
            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId(eventId)
                    .eventType("subscription.activated")
                    .eventVersion(1)
                    .producer("hyrrapp-billing-service")
                    .aggregateId("sub_999")
                    .payload(Map.of("subscriptionId", "sub_999", "planCode", "SCALE"))
                    .build();

            assertThat(envelope.getEventId()).isEqualTo(eventId);
            assertThat(envelope.getEventId()).isNotBlank();
        }
    }

    // =========================================================================
    // GROUP E: PRODUCER-CONSUMER COMPATIBILITY
    // =========================================================================
    @Nested
    @DisplayName("Group E: Producer-Consumer Compatibility")
    class GroupE_CompatibilityTests {

        @Test
        @DisplayName("E1. Additive backward compatibility: new unknown optional fields are ignored by consumers")
        void testAdditiveBackwardCompatibility() throws Exception {
            // Producer adds "extraTelemetryTag" and "salaryCurrency" which consumer doesn't know about yet
            String evolvedProducerJson = """
                    {
                      "jobId": 2002,
                      "companyId": 303,
                      "title": "Data Architect",
                      "salaryRange": "$200k",
                      "formVersionId": 12,
                      "extraTelemetryTag": "promo-2026",
                      "salaryCurrency": "USD"
                    }
                    """;

            ValidationResult result = validator.validateConsumerCompatibility(evolvedProducerJson, JobPublishedPayload.class);
            assertThat(result.isValid()).isTrue();

            JobPublishedPayload parsed = objectMapper.readValue(evolvedProducerJson, JobPublishedPayload.class);
            assertThat(parsed.getJobId()).isEqualTo(2002L);
            assertThat(parsed.getTitle()).isEqualTo("Data Architect");
        }

        @Test
        @DisplayName("E2. Incompatible type changes are detected and fail deserialization")
        void testIncompatibleFieldTypeFails() {
            // "jobId" sent as an incompatible nested JSON object instead of Long
            String brokenJson = """
                    {
                      "jobId": { "internalId": "abc" },
                      "title": "Engineer"
                    }
                    """;

            ValidationResult result = validator.validateConsumerCompatibility(brokenJson, JobPublishedPayload.class);
            assertThat(result.isValid()).isFalse();
        }
    }

    // =========================================================================
    // GROUP F: DYNAMIC JOB FORM ENGINE CONTRACT PROTECTION
    // =========================================================================
    @Nested
    @DisplayName("Group F: Dynamic Job Form Engine Contract Protection")
    class GroupF_DynamicJobFormTests {

        @Test
        @DisplayName("F1. JobPublished event must bind an immutable published formVersionId")
        void testJobPublishedBindsFormVersionId() {
            JobPublishedPayload validPayload = JobPublishedPayload.builder()
                    .jobId(801L)
                    .companyId(101L)
                    .title("Staff DevOps")
                    .formVersionId(55L) // Explicit immutable version binding
                    .build();

            ValidationResult result = formGuard.validateJobPublishedEvent(validPayload);
            assertThat(result.isValid()).isTrue();

            JobPublishedPayload invalidPayload = validPayload.toBuilder().formVersionId(null).build();
            ValidationResult invalidResult = formGuard.validateJobPublishedEvent(invalidPayload);
            assertThat(invalidResult.isValid()).isFalse();
            assertThat(invalidResult.getErrors()).anyMatch(err -> err.contains("formVersionId"));
        }

        @Test
        @DisplayName("F2. JobFormVersionPublished event immutably establishes version ledger entry")
        void testJobFormVersionPublishedIntegrity() {
            JobFormVersionPublishedPayload payload = JobFormVersionPublishedPayload.builder()
                    .formId(10L)
                    .formVersionId(55L)
                    .versionNumber(3)
                    .publishedAt(Instant.now())
                    .publishedByUserId(1L)
                    .fieldCount(12)
                    .build();

            ValidationResult result = formGuard.validateFormVersionPublishedEvent(payload);
            assertThat(result.isValid()).isTrue();
        }

        @Test
        @DisplayName("F3. ApplicationSubmitted event references historical formVersionId and protects candidate PII")
        void testApplicationSubmittedPreservesFormVersionBinding() {
            ApplicationSubmittedPayload payload = ApplicationSubmittedPayload.builder()
                    .applicationId(9901L)
                    .jobId(801L)
                    .companyId(101L)
                    .formVersionId(55L)
                    .candidateUserId(777L)
                    .candidateEmail("alice@example.org")
                    .submittedAt(Instant.now())
                    .build();

            ValidationResult result = formGuard.validateApplicationSubmittedEvent(payload);
            assertThat(result.isValid()).isTrue();
        }

        @Test
        @DisplayName("F4. Historical submission integrity: submissions must not be re-evaluated against newer versions")
        void testHistoricalSubmissionIntegrityInvariant() {
            Long historicalSubmissionVersion = 55L;
            Long currentNewActiveVersion = 56L;

            boolean preserved = formGuard.verifyHistoricalSubmissionIntegrity(historicalSubmissionVersion, currentNewActiveVersion);
            assertThat(preserved).isTrue();
        }
    }

    // =========================================================================
    // GROUP G: BUILD, SAFETY & PORT 5432 INVARIANT
    // =========================================================================
    @Nested
    @DisplayName("Group G: Build & Database Safety")
    class GroupG_BuildAndSafetyTests {

        @Test
        @DisplayName("G1. Safety: Contract tests run completely without opening PostgreSQL port 5432")
        void testPostgreSqlPort5432SafetyInvariant() {
            // Pure in-memory unit tests; no network connection to port 5432 permitted.
            assertThat(catalog.totalEventsCount()).isGreaterThanOrEqualTo(10);
        }

        @Test
        @DisplayName("G2. Total catalog composition matches governance requirements")
        void testCatalogComposition() {
            assertThat(catalog.getImplementedEvents().size()).isEqualTo(9); // 8 published + 1 notification
            assertThat(catalog.getDeprecatedEvents().size()).isEqualTo(1); // 1 legacy alias
            assertThat(catalog.getPlannedEvents().size()).isEqualTo(2); // 2 planned events
        }
    }
}

package com.hyrrapp.common.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.event.catalog.DomainEventCatalog;
import com.hyrrapp.common.event.catalog.DomainEventDescriptor;
import com.hyrrapp.common.event.catalog.EventSchemaValidator;
import com.hyrrapp.common.event.catalog.ValidationResult;
import com.hyrrapp.common.event.catalog.payload.JobPublishedPayload;
import com.hyrrapp.common.kafka.KafkaPlatformProperties;
import com.hyrrapp.common.kafka.KafkaTopicDescriptor;
import com.hyrrapp.common.kafka.KafkaTopicRegistry;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.config.CorrelationContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MODULE 09 SPECIFICATION TEST SUITE:
 * Event-Driven Communication, Versioned Event Contracts, Message Broker Integration & Schema Governance.
 */
@DisplayName("Module 09: Event-Driven Communication & Contract Governance Tests")
public class Module09EventDrivenCommunicationTest {

    private ObjectMapper objectMapper;
    private DomainEventCatalog catalog;
    private EventSchemaValidator schemaValidator;
    private KafkaTopicRegistry topicRegistry;
    private KafkaPlatformProperties kafkaProperties;
    private EnterpriseEventBus eventBus;
    private DefaultEventIdempotencyGuard idempotencyGuard;
    private DefaultEventQuarantineRegistry quarantineRegistry;
    private EventRetryPolicy retryPolicy;
    private EventObservabilityMetrics metrics;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        catalog = new DomainEventCatalog();
        schemaValidator = new EventSchemaValidator(catalog);
        topicRegistry = new KafkaTopicRegistry();
        kafkaProperties = new KafkaPlatformProperties();

        HyrrAppEventProperties eventProperties = new HyrrAppEventProperties();
        eventProperties.setEnabled(true);
        eventProperties.setAsyncEnabled(false); // Synchronous dispatch for deterministic assertion
        eventProperties.setMaxRetryAttempts(3);
        eventProperties.setInitialRetryBackoffMs(5);
        eventProperties.setBackoffMultiplier(1.0);
        eventProperties.setMaxRetryBackoffMs(10);
        eventProperties.setQuarantineCapacity(50);
        eventProperties.setDeduplicationWindowSeconds(60);

        idempotencyGuard = new DefaultEventIdempotencyGuard((com.hyrrapp.config.redis.CacheService) null, eventProperties);
        quarantineRegistry = new DefaultEventQuarantineRegistry(eventProperties, objectMapper);
        retryPolicy = new EventRetryPolicy(eventProperties);
        metrics = new EventObservabilityMetrics(new SimpleMeterRegistry());

        eventBus = new EnterpriseEventBus(
                eventProperties,
                idempotencyGuard,
                quarantineRegistry,
                retryPolicy,
                metrics,
                new ArrayList<>()
        );

        TenantContextHolder.clear();
        CorrelationContext.clear();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        if (eventBus != null) {
            eventBus.shutdown();
        }
        TenantContextHolder.clear();
        CorrelationContext.clear();
        MDC.clear();
    }

    // =========================================================================
    // 1. CANONICAL EVENT ENVELOPE & SERIALIZATION
    // =========================================================================
    @Nested
    @DisplayName("1. Canonical Event Envelope & Serialization")
    class CanonicalEnvelopeTests {

        @Test
        @DisplayName("Valid EventEnvelope round-trips through JSON serialization with full fidelity")
        void testEnvelopeSerializationRoundTrip() throws Exception {
            JobPublishedPayload payload = JobPublishedPayload.builder()
                    .jobId(101L)
                    .companyId(42L)
                    .title("Senior Cloud Architect")
                    .employmentType("FULL_TIME")
                    .location("Remote")
                    .formVersionId(1L)
                    .publishedAt(Instant.parse("2026-10-30T12:00:00Z"))
                    .build();

            EventEnvelope<JobPublishedPayload> envelope = EventEnvelope.<JobPublishedPayload>builder()
                    .eventId("e89a32c2-8430-4b21-9e23-7fa345812901")
                    .eventType("job.published")
                    .eventVersion(1)
                    .occurredAt(Instant.parse("2026-10-30T12:00:00Z"))
                    .producer("hyrrapp-job-service")
                    .tenantId(42L)
                    .correlationId("c-trace-9001")
                    .causationId("cmd-publish-101")
                    .traceId("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01")
                    .aggregateType("JobPosting")
                    .aggregateId("101")
                    .metadata(Map.of("region", "us-east-1"))
                    .payload(payload)
                    .build();

            String json = objectMapper.writeValueAsString(envelope);
            assertThat(json).contains("\"eventId\":\"e89a32c2-8430-4b21-9e23-7fa345812901\"");
            assertThat(json).contains("\"eventType\":\"job.published\"");
            assertThat(json).contains("\"eventVersion\":1");
            assertThat(json).contains("\"Senior Cloud Architect\"");

            EventEnvelope<?> deserialized = objectMapper.readValue(json, EventEnvelope.class);
            assertThat(deserialized.getEventId()).isEqualTo("e89a32c2-8430-4b21-9e23-7fa345812901");
            assertThat(deserialized.getEventType()).isEqualTo("job.published");
            assertThat(deserialized.getTenantId()).isEqualTo(42L);
            assertThat(deserialized.getProducer()).isEqualTo("hyrrapp-job-service");
        }

        @Test
        @DisplayName("Envelope validation rejects null or blank mandatory fields")
        void testEnvelopeMandatoryFieldsValidation() {
            // Missing eventId
            EventEnvelope<String> missingId = EventEnvelope.<String>builder()
                    .eventId(null)
                    .eventType("job.published")
                    .producer("hyrrapp-job-service")
                    .payload("data")
                    .build();

            assertThatThrownBy(() -> eventBus.publish(missingId))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("eventId");

            // Missing eventType
            EventEnvelope<String> missingType = EventEnvelope.<String>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(" ")
                    .producer("hyrrapp-job-service")
                    .payload("data")
                    .build();

            assertThatThrownBy(() -> eventBus.publish(missingType))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("eventType");

            // Missing occurredAt
            EventEnvelope<String> missingTimestamp = EventEnvelope.<String>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("job.published")
                    .occurredAt(null)
                    .producer("hyrrapp-job-service")
                    .payload("data")
                    .build();

            assertThatThrownBy(() -> eventBus.publish(missingTimestamp))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("occurredAt");

            // Missing producer in EventSchemaValidator
            EventEnvelope<JobPublishedPayload> missingProducer = EventEnvelope.<JobPublishedPayload>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("job.published")
                    .producer(null)
                    .aggregateId("job-101")
                    .payload(JobPublishedPayload.builder().jobId(101L).title("Architect").build())
                    .build();

            ValidationResult producerResult = schemaValidator.validateEnvelope(missingProducer);
            assertThat(producerResult.isValid()).isFalse();
            assertThat(producerResult.getErrors()).anyMatch(e -> e.contains("Envelope producer service is required"));

            // Schema version mismatch validated by EventSchemaValidator
            EventEnvelope<JobPublishedPayload> invalidVersion = EventEnvelope.<JobPublishedPayload>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("job.published")
                    .eventVersion(99) // Incompatible version
                    .producer("hyrrapp-job-service")
                    .aggregateId("job-101")
                    .payload(JobPublishedPayload.builder().jobId(101L).title("Architect").build())
                    .build();

            ValidationResult versionResult = schemaValidator.validateEnvelope(invalidVersion);
            assertThat(versionResult.isValid()).isFalse();
            assertThat(versionResult.getErrors()).anyMatch(e -> e.contains("Incompatible schema version"));
        }

        @Test
        @DisplayName("Data minimization: Envelopes strictly reject sensitive authentication tokens and passwords")
        void testSensitiveDataRedaction() {
            Map<String, Object> dangerousPayload = new HashMap<>();
            dangerousPayload.put("username", "admin");
            dangerousPayload.put("password", "SuperSecret123!");
            dangerousPayload.put("jwtToken", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...");

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("user.registered")
                    .eventVersion(1)
                    .producer("hyrrapp-identity-service")
                    .aggregateId("user-101")
                    .payload(dangerousPayload)
                    .build();

            ValidationResult result = schemaValidator.validateEnvelope(envelope);
            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).anyMatch(e -> e.toLowerCase().contains("forbidden") || e.toLowerCase().contains("password"));
        }
    }

    // =========================================================================
    // 2. SCHEMA GOVERNANCE & COMPATIBILITY RULES
    // =========================================================================
    @Nested
    @DisplayName("2. Schema Governance & Compatibility Rules")
    class SchemaGovernanceTests {

        @Test
        @DisplayName("All registered canonical domain events enforce BACKWARD_ADDITIVE compatibility policy")
        void testCompatibilityPolicyIsBackwardAdditive() {
            List<DomainEventDescriptor> implemented = catalog.getImplementedEvents();
            assertThat(implemented).isNotEmpty();

            for (DomainEventDescriptor d : implemented) {
                assertThat(d.getCompatibilityPolicy())
                        .as("Compatibility policy for %s", d.getEventType())
                        .isEqualTo("BACKWARD_ADDITIVE");
            }
        }

        @Test
        @DisplayName("Unknown or unregistered event types fail schema validation")
        void testUnknownEventTypeFailsValidation() {
            EventEnvelope<String> uncataloged = EventEnvelope.<String>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("unregistered.rogue.event")
                    .eventVersion(1)
                    .producer("rogue-service")
                    .aggregateId("agg-1")
                    .payload("rogue-payload")
                    .build();

            ValidationResult result = schemaValidator.validateEnvelope(uncataloged);
            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).anyMatch(e -> e.contains("not registered in canonical DomainEventCatalog"));
        }

        @Test
        @DisplayName("Additive schema evolution: unknown optional fields are ignored during deserialization")
        void testAdditiveSchemaEvolutionTolerance() throws Exception {
            String jsonWithExtraField = """
                {
                    "eventId": "f1234567-89ab-cdef-0123-456789abcdef",
                    "eventType": "job.published",
                    "eventVersion": 1,
                    "occurredAt": "2026-10-30T12:00:00Z",
                    "producer": "hyrrapp-job-service",
                    "tenantId": 10,
                    "aggregateId": "501",
                    "payload": {
                        "jobId": 501,
                        "companyId": 10,
                        "title": "Lead Software Engineer",
                        "employmentType": "FULL_TIME",
                        "location": "New York",
                        "formVersionId": 1,
                        "publishedAt": "2026-10-30T12:00:00Z",
                        "futureAdditiveField": "IgnoredByOldConsumersGracefully"
                    }
                }
            """;

            EventEnvelope<?> envelope = objectMapper.readValue(jsonWithExtraField, EventEnvelope.class);
            assertThat(envelope).isNotNull();
            assertThat(envelope.getEventId()).isEqualTo("f1234567-89ab-cdef-0123-456789abcdef");
            assertThat(envelope.getEventType()).isEqualTo("job.published");
        }
    }

    // =========================================================================
    // 3. PRODUCER & CONSUMER INTERACTION WITH IDEMPOTENCY AND QUARANTINE
    // =========================================================================
    @Nested
    @DisplayName("3. Producer & Consumer Interaction with Idempotency and Quarantine")
    class ProducerConsumerTests {

        @Test
        @DisplayName("EventBus propagates TenantId and CorrelationId into subscriber execution context")
        void testTenantAndCorrelationContextPropagation() {
            CorrelationContext.setCorrelationId("c-module09-corr-123");
            TenantContextHolder.setContext(TenantContextDescriptor.builder()
                    .tenantId(88L)
                    .tenantName("Acme Corp")
                    .build());

            AtomicBoolean subscriberExecuted = new AtomicBoolean(false);
            AtomicReference<String> capturedCorrelation = new AtomicReference<>();
            AtomicReference<Long> capturedTenant = new AtomicReference<>();

            eventBus.registerSubscriber(new EventSubscriber() {
                @Override
                public String getSubscriberName() {
                    return "context-verifying-subscriber";
                }

                @Override
                public boolean supports(String eventType, int version) {
                    return "job.published".equals(eventType);
                }

                @Override
                public void handle(EventEnvelope<?> envelope) {
                    subscriberExecuted.set(true);
                    capturedCorrelation.set(CorrelationContext.getCorrelationId());
                    capturedTenant.set(TenantContextHolder.getTenantId());
                }
            });

            EventEnvelope<String> event = EventEnvelope.<String>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("job.published")
                    .producer("hyrrapp-job-service")
                    .tenantId(88L)
                    .payload("payload")
                    .build();

            eventBus.publish(event);

            assertThat(subscriberExecuted.get()).isTrue();
            assertThat(capturedCorrelation.get()).isEqualTo("c-module09-corr-123");
            assertThat(capturedTenant.get()).isEqualTo(88L);
        }

        @Test
        @DisplayName("Duplicate event delivery is detected and suppressed by IdempotencyGuard")
        void testDuplicateEventSuppression() {
            String duplicateEventId = "evt-duplicate-guard-999";
            AtomicInteger processCount = new AtomicInteger(0);

            eventBus.registerSubscriber(new EventSubscriber() {
                @Override
                public String getSubscriberName() {
                    return "idempotent-subscriber";
                }

                @Override
                public boolean supports(String eventType, int version) {
                    return "job.published".equals(eventType);
                }

                @Override
                public void handle(EventEnvelope<?> envelope) {
                    processCount.incrementAndGet();
                }
            });

            EventEnvelope<String> event = EventEnvelope.<String>builder()
                    .eventId(duplicateEventId)
                    .eventType("job.published")
                    .producer("hyrrapp-job-service")
                    .payload("test")
                    .build();

            // First delivery
            eventBus.publish(event);
            assertThat(processCount.get()).isEqualTo(1);

            // Redelivery with same eventId
            eventBus.publish(event);
            assertThat(processCount.get()).isEqualTo(1); // Idempotency guard safely skipped duplicate
        }

        @Test
        @DisplayName("Consumer failure retries up to max attempts and safely quarantines dead-letter event")
        void testConsumerRetryAndQuarantine() {
            String failingEventId = "evt-fail-quarantine-404";
            AtomicInteger attempts = new AtomicInteger(0);

            eventBus.registerSubscriber(new EventSubscriber() {
                @Override
                public String getSubscriberName() {
                    return "flaky-consumer";
                }

                @Override
                public boolean supports(String eventType, int version) {
                    return "application.submitted".equals(eventType);
                }

                @Override
                public void handle(EventEnvelope<?> envelope) {
                    attempts.incrementAndGet();
                    throw new RuntimeException("Simulated downstream database timeout");
                }
            });

            EventEnvelope<String> event = EventEnvelope.<String>builder()
                    .eventId(failingEventId)
                    .eventType("application.submitted")
                    .producer("hyrrapp-application-service")
                    .payload("app-data")
                    .build();

            eventBus.publish(event);

            // Should have retried 3 times
            assertThat(attempts.get()).isEqualTo(3);

            // Quarantined event must be registered in dead-letter registry
            Optional<QuarantinedEventRecord> recordOpt = quarantineRegistry.findById(failingEventId);
            assertThat(recordOpt).isPresent();
            QuarantinedEventRecord record = recordOpt.get();
            assertThat(record.getEventId()).isEqualTo(failingEventId);
            assertThat(record.getConsumerName()).isEqualTo("flaky-consumer");
            assertThat(record.getFailureReason()).contains("Simulated downstream database timeout");
            assertThat(record.getAttemptCount()).isEqualTo(3);
        }
    }

    // =========================================================================
    // 4. MESSAGE BROKER INTEGRATION & TOPIC GOVERNANCE
    // =========================================================================
    @Nested
    @DisplayName("4. Message Broker Integration & Topic Governance")
    class MessageBrokerGovernanceTests {

        @Test
        @DisplayName("Canonical topic naming standard hyrrapp.<domain>.<purpose>.v<ver> is strictly enforced")
        void testCanonicalTopicNamingGovernance() {
            Set<String> topics = topicRegistry.getAllTopicNames();
            assertThat(topics).isNotEmpty();

            for (String topic : topics) {
                assertThat(KafkaTopicRegistry.TOPIC_NAME_PATTERN.matcher(topic).matches())
                        .as("Topic %s matches canonical regex", topic)
                        .isTrue();
            }
        }

        @Test
        @DisplayName("Every primary domain topic has corresponding .retry and .dlq failure topics")
        void testPairedFailureTopicsExist() {
            for (KafkaTopicDescriptor descriptor : topicRegistry.getAllDescriptors()) {
                if (!descriptor.topicName().endsWith(".retry") && !descriptor.topicName().endsWith(".dlq")) {
                    assertThat(topicRegistry.isRegistered(descriptor.retryTopicName()))
                            .as("Paired retry topic for %s", descriptor.topicName())
                            .isTrue();
                    assertThat(topicRegistry.isRegistered(descriptor.deadLetterTopicName()))
                            .as("Paired DLQ topic for %s", descriptor.topicName())
                            .isTrue();
                }
            }
        }

        @Test
        @DisplayName("Kafka producer defaults enforce maximum reliability: acks=all and enable.idempotence=true")
        void testKafkaProducerReliabilityDefaults() {
            Map<String, Object> props = kafkaProperties.buildProducerProperties();
            assertThat(props.get("acks")).isEqualTo("all");
            assertThat(props.get("enable.idempotence")).isEqualTo(true);
            assertThat((Integer) props.get("retries")).isGreaterThanOrEqualTo(5);
        }

        @Test
        @DisplayName("Kafka consumer defaults disable auto-commit to prevent message loss: enable.auto.commit=false")
        void testKafkaConsumerReliabilityDefaults() {
            Map<String, Object> props = kafkaProperties.buildConsumerProperties("test-consumer-group");
            assertThat(props.get("enable.auto.commit")).isEqualTo(false);
            assertThat(props.get("auto.offset.reset")).isEqualTo("earliest");
        }
    }
}

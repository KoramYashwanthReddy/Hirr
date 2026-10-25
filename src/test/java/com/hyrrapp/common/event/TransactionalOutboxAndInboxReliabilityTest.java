package com.hyrrapp.common.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryEnqueuer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Transactional Outbox, Consumer Inbox, and Event Reliability Verification Suite (Module 16).
 *
 * Verifies:
 * 1. Transactional Outbox atomicity and CloudEvents envelope persistence.
 * 2. Multi-instance relay leasing, claim tokens, and stale worker fencing.
 * 3. Bounded exponential backoff, jitter, and dead-letter queue routing.
 * 4. Expired lease recovery for worker crash scenarios.
 * 5. 3-Tier Consumer Inbox deduplication (L1 Redis, L2 Memory, L3 PostgreSQL).
 * 6. Concurrent duplicate suppression via database unique constraints.
 * 7. Safe retention purging strictly preserving unresolved/quarantined events.
 * 8. End-to-end integration between Outbox Relay and EnterpriseEventBus.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 16: Transactional Outbox, Inbox & Event Reliability Verification")
public class TransactionalOutboxAndInboxReliabilityTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ConsumerInboxRepository consumerInboxRepository;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private WebhookDeliveryEnqueuer webhookDeliveryEnqueuer;

    @Mock
    private CacheService cacheService;

    private ObjectMapper objectMapper;
    private TransactionalOutboxService outboxService;
    private ReliableOutboxEventPublisher outboxPublisher;
    private OutboxConsumerDeduplicationService deduplicationService;
    private DefaultEventIdempotencyGuard idempotencyGuard;
    private HyrrAppEventProperties properties;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        properties = new HyrrAppEventProperties();
        properties.setDeduplicationWindowSeconds(3600);

        outboxService = new TransactionalOutboxService(outboxEventRepository, objectMapper);

        outboxPublisher = new ReliableOutboxEventPublisher(
                outboxEventRepository, applicationEventPublisher, webhookDeliveryEnqueuer, objectMapper
        );

        deduplicationService = new OutboxConsumerDeduplicationService(consumerInboxRepository);

        idempotencyGuard = new DefaultEventIdempotencyGuard(
                cacheService, consumerInboxRepository, properties
        );

        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));
        when(consumerInboxRepository.save(any(ConsumerInboxEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Nested
    @DisplayName("1. Transactional Outbox & CloudEvents Envelope Recording")
    class OutboxRecordingTests {

        @Test
        @DisplayName("Atomic Outbox Recording: EventEnvelope is persisted with CloudEvents metadata")
        void testAtomicEventRecordingFromEventEnvelope() {
            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("evt-mod16-101")
                    .eventType("job.published")
                    .eventVersion(2)
                    .tenantId(88L)
                    .correlationId("corr-mod16-abc")
                    .causationId("cmd-publish-job-1")
                    .aggregateType("Job")
                    .aggregateId("999")
                    .payload(Map.of("title", "Principal Distributed Systems Engineer", "salary", 250000))
                    .build();

            OutboxEvent saved = outboxService.recordEnvelope(envelope, 42L, 5L);

            assertThat(saved).isNotNull();
            assertThat(saved.getEventId()).isEqualTo("evt-mod16-101");
            assertThat(saved.getEventType()).isEqualTo(EventType.JOB_POSTING_PUBLISHED);
            assertThat(saved.getAggregateType()).isEqualTo("Job");
            assertThat(saved.getAggregateId()).isEqualTo(999L);
            assertThat(saved.getUserId()).isEqualTo(42L);
            assertThat(saved.getAggregateVersion()).isEqualTo(5L);
            assertThat(saved.getTenantId()).isEqualTo("88");
            assertThat(saved.getCorrelationId()).isEqualTo("corr-mod16-abc");
            assertThat(saved.getCausationId()).isEqualTo("cmd-publish-job-1");
            assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(saved.getAttemptCount()).isEqualTo(0);
            assertThat(saved.getPayload()).contains("Principal Distributed Systems Engineer");

            verify(outboxEventRepository, times(1)).save(any(OutboxEvent.class));
        }

        @Test
        @DisplayName("Validation: Rejects null event envelope or null eventType")
        void testValidationRejectsInvalidEnvelope() {
            assertThatThrownBy(() -> outboxService.recordEnvelope(null))
                    .isInstanceOf(IllegalArgumentException.class);

            EventEnvelope<?> invalidEnvelope = EventEnvelope.builder().eventType(null).build();
            assertThatThrownBy(() -> outboxService.recordEnvelope(invalidEnvelope))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Event Type Resolution: Maps canonical dot-notation to EventType enum safely")
        void testEventTypeResolution() {
            assertThat(outboxService.resolveEventType("job.published")).isEqualTo(EventType.JOB_POSTING_PUBLISHED);
            assertThat(outboxService.resolveEventType("job.created")).isEqualTo(EventType.JOB_POSTING_CREATED);
            assertThat(outboxService.resolveEventType("subscription.activated")).isEqualTo(EventType.SUBSCRIPTION_ACTIVATED);
            assertThat(outboxService.resolveEventType("application.submitted")).isEqualTo(EventType.APPLICATION_SUBMITTED);
            assertThat(outboxService.resolveEventType("non.existent.type")).isEqualTo(EventType.SCHEDULED);
        }
    }

    @Nested
    @DisplayName("2. Outbox Relay Leasing, Concurrency & Fencing")
    class RelayLeasingAndFencingTests {

        @Test
        @DisplayName("Lease Claiming: Claims pending batch and generates unique lease tokens")
        void testOutboxLeaseClaimingConcurrencyAndToken() {
            OutboxEvent pendingEvent = OutboxEvent.builder()
                    .id(1L)
                    .eventId("evt-lease-1")
                    .eventType(EventType.JOB_POSTING_PUBLISHED)
                    .aggregateType("Job")
                    .aggregateId(500L)
                    .status(OutboxStatus.PENDING)
                    .availableAt(LocalDateTime.now().minusSeconds(5))
                    .attemptCount(0)
                    .build();

            when(outboxEventRepository.findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(
                    eq(OutboxStatus.PENDING), any(LocalDateTime.class), any(PageRequest.class)
            )).thenReturn(List.of(pendingEvent));

            List<ReliableOutboxEventPublisher.ClaimedEvent> claimed = outboxPublisher.claimPendingBatch(10);

            assertThat(claimed).hasSize(1);
            assertThat(claimed.get(0).claimToken()).isNotBlank();
            assertThat(claimed.get(0).event().getStatus()).isEqualTo(OutboxStatus.PROCESSING);
            assertThat(claimed.get(0).event().getClaimUntil()).isAfter(LocalDateTime.now());
            assertThat(claimed.get(0).event().getAttemptCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("Fencing: Stale worker with expired/stolen claim token cannot record outcome")
        void testStaleWorkerFencingPreventsOverwrite() {
            when(outboxEventRepository.findByEventIdAndClaimToken("evt-stale", "stale-token-123"))
                    .thenReturn(Optional.empty()); // Stolen or expired token

            outboxPublisher.recordPublicationOutcome("evt-stale", "stale-token-123", true, null);

            verify(outboxEventRepository, never()).save(any(OutboxEvent.class));
        }

        @Test
        @DisplayName("Successful Publication: Atomically transitions outbox record to PROCESSED")
        void testPublicationSuccessUpdatesProcessedState() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-success-1")
                    .eventType(EventType.SUBSCRIPTION_ACTIVATED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-valid-1")
                    .attemptCount(1)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-success-1", "token-valid-1"))
                    .thenReturn(Optional.of(event));

            outboxPublisher.recordPublicationOutcome("evt-success-1", "token-valid-1", true, null);

            assertThat(event.getStatus()).isEqualTo(OutboxStatus.PROCESSED);
            assertThat(event.getClaimToken()).isNull();
            assertThat(event.getClaimUntil()).isNull();
            assertThat(event.getProcessedAt()).isNotNull();
            assertThat(event.getFailureReason()).isNull();

            verify(outboxEventRepository, times(1)).save(event);
        }
    }

    @Nested
    @DisplayName("3. Retries, Backoff, Recovery & Dead-Letter Routing")
    class RetryAndRecoveryTests {

        @Test
        @DisplayName("Exponential Backoff: Reschedules failed event with jitter and PENDING status")
        void testExponentialBackoffWithJitterOnFailure() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-retry-1")
                    .eventType(EventType.PAYMENT_CONFIRMED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-retry-1")
                    .attemptCount(2)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-retry-1", "token-retry-1"))
                    .thenReturn(Optional.of(event));

            outboxPublisher.recordPublicationOutcome("evt-retry-1", "token-retry-1", false, "Connection refused");

            assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(event.getClaimToken()).isNull();
            assertThat(event.getClaimUntil()).isNull();
            assertThat(event.getFailureReason()).isEqualTo("Connection refused");
            assertThat(event.getAvailableAt()).isAfter(LocalDateTime.now());
        }

        @Test
        @DisplayName("Max Retry Exhaustion: Transitions event to DEAD_LETTER after 5 attempts")
        void testMaxRetryExhaustionRoutesToDeadLetter() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-dead-1")
                    .eventType(EventType.PAYMENT_FAILED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-dead-1")
                    .attemptCount(5)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-dead-1", "token-dead-1"))
                    .thenReturn(Optional.of(event));

            outboxPublisher.recordPublicationOutcome("evt-dead-1", "token-dead-1", false, "Downstream Service 503");

            assertThat(event.getStatus()).isEqualTo(OutboxStatus.DEAD_LETTER);
            assertThat(event.getFailureReason()).isEqualTo("Downstream Service 503");
            assertThat(outboxPublisher.getDeadLetterCount().get()).isEqualTo(1);
        }

        @Test
        @DisplayName("Lease Recovery: Reclaims expired worker leases back to PENDING")
        void testExpiredClaimRecoveryRestoresPendingStatus() {
            OutboxEvent expiredEvent = OutboxEvent.builder()
                    .eventId("evt-crash-recovered")
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("crashed-worker-token")
                    .claimUntil(LocalDateTime.now().minusSeconds(10))
                    .attemptCount(1)
                    .build();

            when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any(LocalDateTime.class)))
                    .thenReturn(List.of(expiredEvent));

            int recovered = outboxPublisher.recoverExpiredClaims();

            assertThat(recovered).isEqualTo(1);
            assertThat(expiredEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(expiredEvent.getClaimToken()).isNull();
            assertThat(expiredEvent.getClaimUntil()).isNull();
            assertThat(outboxPublisher.getReclaimedClaimsCount().get()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("4. Consumer Inbox & 3-Tier Idempotency Engine")
    class ConsumerInboxTests {

        @Test
        @DisplayName("First Delivery: Consumer executes business logic and atomically records inbox receipt")
        void testConsumerInboxIdempotencyFirstDeliveryExecutes() {
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-cons-1", "BillingConsumer"))
                    .thenReturn(false);

            AtomicInteger executionCount = new AtomicInteger(0);

            boolean executed = deduplicationService.executeIfNew(
                    "evt-cons-1", "BillingConsumer", "tenant_alpha", executionCount::incrementAndGet
            );

            assertThat(executed).isTrue();
            assertThat(executionCount.get()).isEqualTo(1);
            verify(consumerInboxRepository, times(1)).save(any(ConsumerInboxEntity.class));
        }

        @Test
        @DisplayName("Duplicate Delivery: Suppresses duplicate business execution")
        void testConsumerInboxDuplicateDeliverySuppressesExecution() {
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-cons-dup", "BillingConsumer"))
                    .thenReturn(true);

            AtomicInteger executionCount = new AtomicInteger(0);

            boolean executed = deduplicationService.executeIfNew(
                    "evt-cons-dup", "BillingConsumer", "tenant_alpha", executionCount::incrementAndGet
            );

            assertThat(executed).isFalse();
            assertThat(executionCount.get()).isEqualTo(0);
            verify(consumerInboxRepository, never()).save(any(ConsumerInboxEntity.class));
        }

        @Test
        @DisplayName("Concurrency Safety: Database unique constraint handles race conditions cleanly")
        void testConcurrentConsumerDuplicateCaughtByDatabaseConstraint() {
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-race", "CandidateConsumer"))
                    .thenReturn(false);

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenThrow(new DataIntegrityViolationException("Duplicate key violation on uk_consumer_inbox_event_consumer"));

            AtomicInteger counter = new AtomicInteger(0);
            boolean executed = deduplicationService.executeIfNew(
                    "evt-race", "CandidateConsumer", "tenant_1", counter::incrementAndGet
            );

            assertThat(executed).isFalse();
        }

        @Test
        @DisplayName("Supplier Overload: Returns Optional of result for new delivery or empty on duplicate")
        void testConsumerInboxSupplierOverload() {
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-val-1", "AnalyticsConsumer"))
                    .thenReturn(false);

            Optional<String> result = deduplicationService.executeSupplierIfNew(
                    "evt-val-1", "AnalyticsConsumer", "tenant_1", () -> "COMPUTED_METRIC_VALUE"
            );

            assertThat(result).isPresent();
            assertThat(result.get()).isEqualTo("COMPUTED_METRIC_VALUE");

            // On duplicate delivery:
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-val-1", "AnalyticsConsumer"))
                    .thenReturn(true);

            Optional<String> duplicateResult = deduplicationService.executeSupplierIfNew(
                    "evt-val-1", "AnalyticsConsumer", "tenant_1", () -> "COMPUTED_METRIC_VALUE"
            );

            assertThat(duplicateResult).isEmpty();
        }

        @Test
        @DisplayName("3-Tier Idempotency Guard: Checks L1 Redis -> L2 Memory -> L3 PostgreSQL Inbox")
        void testThreeTierIdempotencyGuardResolution() {
            // Scenario: Redis down, Local cache empty -> Falls back to L3 PostgreSQL Consumer Inbox
            when(cacheService.isAvailable()).thenReturn(false);
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-l3-test", "PaymentConsumer"))
                    .thenReturn(true);

            boolean isDup = idempotencyGuard.isDuplicate("evt-l3-test", "PaymentConsumer");

            assertThat(isDup).isTrue();

            // When marking processed, saves to L3 Consumer Inbox
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-new-l3", "PaymentConsumer"))
                    .thenReturn(false);

            idempotencyGuard.markProcessed("evt-new-l3", "PaymentConsumer");

            verify(consumerInboxRepository, times(1)).save(any(ConsumerInboxEntity.class));
        }
    }

    @Nested
    @DisplayName("5. Safe Retention Purge & Boundary Verification")
    class RetentionAndPurgeTests {

        @Test
        @DisplayName("Retention Purge: Strictly purges only PROCESSED outbox events older than cutoff")
        void testOutboxRetentionPurgeStrictlyCleansOnlyProcessed() {
            when(outboxEventRepository.deleteByStatusAndProcessedAtBefore(eq(OutboxStatus.PROCESSED), any(LocalDateTime.class)))
                    .thenReturn(45);

            int deleted = outboxPublisher.purgeCompletedOutboxEvents(14);

            assertThat(deleted).isEqualTo(45);
            verify(outboxEventRepository, times(1))
                    .deleteByStatusAndProcessedAtBefore(eq(OutboxStatus.PROCESSED), any(LocalDateTime.class));
        }

        @Test
        @DisplayName("Retention Purge: Strictly purges only PROCESSED inbox records older than cutoff")
        void testInboxRetentionPurgeStrictlyCleansOnlyProcessed() {
            when(consumerInboxRepository.deleteByStatusAndProcessedAtBefore(any(LocalDateTime.class)))
                    .thenReturn(120);

            int deleted = deduplicationService.purgeCompletedInboxRecords(30);

            assertThat(deleted).isEqualTo(120);
            verify(consumerInboxRepository, times(1))
                    .deleteByStatusAndProcessedAtBefore(any(LocalDateTime.class));
        }

        @Test
        @DisplayName("Retention Validation: Rejects invalid retention window (< 1 day)")
        void testRetentionWindowValidation() {
            assertThatThrownBy(() -> outboxPublisher.purgeCompletedOutboxEvents(0))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> deduplicationService.purgeCompletedInboxRecords(-5))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("6. Enterprise Event Bus Integration")
    class EnterpriseEventBusIntegrationTests {

        @Test
        @DisplayName("Relay Bridge: Outbox publication dispatches through EnterpriseEventBus to subscribers")
        void testRelayDispatchThroughEnterpriseEventBus() {
            EnterpriseEventBus eventBus = mock(EnterpriseEventBus.class);
            ObjectProvider<EnterpriseEventBus> busProvider = mock(ObjectProvider.class);
            when(busProvider.getIfAvailable()).thenReturn(eventBus);

            outboxPublisher.setEnterpriseEventBusProvider(busProvider);

            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .eventId("evt-relay-bus-1")
                    .eventType(EventType.JOB_POSTING_PUBLISHED)
                    .aggregateType("Job")
                    .aggregateId(44L)
                    .tenantId("tenant_acme")
                    .correlationId("corr-bus-123")
                    .payload("{\"title\":\"Tech Lead\"}")
                    .status(OutboxStatus.PENDING)
                    .availableAt(LocalDateTime.now().minusSeconds(1))
                    .build();

            when(outboxEventRepository.findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(
                    eq(OutboxStatus.PENDING), any(LocalDateTime.class), any(PageRequest.class)
            )).thenReturn(List.of(outboxEvent));

            when(outboxEventRepository.findByEventIdAndClaimToken(eq("evt-relay-bus-1"), anyString()))
                    .thenReturn(Optional.of(outboxEvent));

            int processed = outboxPublisher.publishPendingEvents(10);

            assertThat(processed).isEqualTo(1);
            verify(applicationEventPublisher, times(1)).publishEvent(any(com.hyrrapp.modules.automation.event.DomainEvent.class));
            verify(webhookDeliveryEnqueuer, times(1)).enqueue(any(com.hyrrapp.modules.automation.event.DomainEvent.class));
            verify(eventBus, times(1)).publish(any(EventEnvelope.class));
            assertThat(outboxPublisher.getPublishedSuccessCount().get()).isEqualTo(1);
        }
    }
}

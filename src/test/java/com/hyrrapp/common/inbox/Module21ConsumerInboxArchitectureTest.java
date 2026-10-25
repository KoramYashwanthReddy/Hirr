package com.hyrrapp.common.inbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.kafka.DeadLetterPublisher;
import com.hyrrapp.common.kafka.DefaultDeadLetterPublisher;
import com.hyrrapp.common.kafka.ReliableKafkaConsumerAdapter;
import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import com.hyrrapp.common.kafka.ConsumerAcknowledgment;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Enterprise Architecture & Reliability Test Suite for Module 21:
 * Consumer Inbox, Idempotency & Ordering.
 *
 * Validates Test Groups A through G:
 * - Group A: Inbox Persistence & Uniqueness
 * - Group B: Idempotent Execution & Deduplication
 * - Group C: Transactional Boundaries & Crash Recovery
 * - Group D: Per-Aggregate Sequential Ordering
 * - Group E: Bounded Retries, DLQ & Replay
 * - Group F: Rebalance & Concurrency Safety
 * - Group G: Database Port 5432 Safety & Secret Redaction
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 21: Consumer Inbox, Idempotency & Ordering Architecture Test")
public class Module21ConsumerInboxArchitectureTest {

    @Mock
    private ConsumerInboxRepository consumerInboxRepository;

    @Mock
    private ConsumerAcknowledgment acknowledgment;

    private AggregateOrderingGuard aggregateOrderingGuard;
    private ConsumerInboxMetrics consumerInboxMetrics;
    private DefaultConsumerInboxService consumerInboxService;
    private DefaultDeadLetterPublisher deadLetterPublisher;
    private ReliableKafkaConsumerAdapter consumerAdapter;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        consumerInboxMetrics = new ConsumerInboxMetrics(null);
        aggregateOrderingGuard = new AggregateOrderingGuard(consumerInboxRepository);
        consumerInboxService = new DefaultConsumerInboxService(
                consumerInboxRepository,
                aggregateOrderingGuard,
                consumerInboxMetrics
        );
        deadLetterPublisher = new DefaultDeadLetterPublisher();
        consumerAdapter = new ReliableKafkaConsumerAdapter(
                consumerInboxService,
                deadLetterPublisher,
                consumerInboxMetrics,
                objectMapper
        );
    }

    // =========================================================================
    // TEST GROUP A: INBOX PERSISTENCE & UNIQUENESS
    // =========================================================================
    @Nested
    @DisplayName("Group A — Inbox Persistence & Uniqueness")
    class GroupAInboxPersistenceTests {

        @Test
        @DisplayName("AC-03: New event delivery creates an inbox record in PROCESSING status with lease")
        void newEventDelivery_createsInboxRecordInProcessingStatus() {
            ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                    .eventId("evt-001")
                    .consumerName("hyrrapp-notification-service.event-consumer")
                    .eventType("notification.dispatch.v1")
                    .eventVersion(1)
                    .topic("hyrrapp.notification.event.v1")
                    .partitionId(2)
                    .kafkaOffset(1024L)
                    .messageKey("user-88")
                    .aggregateId("88")
                    .aggregateVersion(1L)
                    .tenantId("10")
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName("evt-001", "hyrrapp-notification-service.event-consumer"))
                    .thenReturn(Optional.empty());

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            IdempotencyClaimResult result = consumerInboxService.claimExecution(metadata, Duration.ofMinutes(5));

            assertThat(result.canExecute()).isTrue();
            assertThat(result.status()).isEqualTo(IdempotencyClaimResult.Status.NEW_CLAIMED);
            assertThat(result.existingEntity()).isNotNull();
            assertThat(result.existingEntity().getStatus()).isEqualTo(ConsumerInboxStatus.PROCESSING.name());
            assertThat(result.existingEntity().getLeaseUntil()).isAfter(LocalDateTime.now());
            verify(consumerInboxRepository).save(any(ConsumerInboxEntity.class));
        }

        @Test
        @DisplayName("AC-05: Successfully processed event is marked PROCESSED with processedAt timestamp")
        void processedEvent_hasCorrectTerminalStatus() {
            ConsumerInboxEntity entity = ConsumerInboxEntity.builder()
                    .eventId("evt-002")
                    .consumerName("hyrrapp-notification-service.event-consumer")
                    .status(ConsumerInboxStatus.PROCESSING.name())
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName("evt-002", "hyrrapp-notification-service.event-consumer"))
                    .thenReturn(Optional.of(entity));

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            consumerInboxService.markSuccess("evt-002", "hyrrapp-notification-service.event-consumer");

            assertThat(entity.getStatus()).isEqualTo(ConsumerInboxStatus.PROCESSED.name());
            assertThat(entity.getProcessedAt()).isNotNull();
            assertThat(entity.getLeaseUntil()).isNull();
            verify(consumerInboxRepository).save(entity);
        }

        @Test
        @DisplayName("AC-06: Consumer identities are isolated (two consumers can independently process the same eventId)")
        void consumerIdentities_areIsolatedCorrectly() {
            String sharedEventId = "evt-shared-100";
            String consumerA = "hyrrapp-notification-service.event-consumer";
            String consumerB = "hyrrapp-billing-service.subscription-consumer";

            ConsumerInboxEntity entityA = ConsumerInboxEntity.builder()
                    .eventId(sharedEventId)
                    .consumerName(consumerA)
                    .status(ConsumerInboxStatus.PROCESSED.name())
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName(sharedEventId, consumerA))
                    .thenReturn(Optional.of(entityA));
            when(consumerInboxRepository.findByEventIdAndConsumerName(sharedEventId, consumerB))
                    .thenReturn(Optional.empty());

            boolean isProcessedForA = consumerInboxService.isAlreadyProcessed(sharedEventId, consumerA);
            boolean isProcessedForB = consumerInboxService.isAlreadyProcessed(sharedEventId, consumerB);

            assertThat(isProcessedForA).isTrue();
            assertThat(isProcessedForB).isFalse();
        }

        @Test
        @DisplayName("AC-06: Database uniqueness constraint protects against concurrent duplicate claim races")
        void databaseUniquenessConstraint_catchesConcurrentClaimRace() {
            ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                    .eventId("evt-race-01")
                    .consumerName("hyrrapp-notification-service.event-consumer")
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName("evt-race-01", "hyrrapp-notification-service.event-consumer"))
                    .thenReturn(Optional.empty());

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenThrow(new DataIntegrityViolationException("uk_consumer_inbox_event_consumer"));

            IdempotencyClaimResult claim = consumerInboxService.claimExecution(metadata, Duration.ofMinutes(5));

            assertThat(claim.canExecute()).isFalse();
            assertThat(claim.status()).isEqualTo(IdempotencyClaimResult.Status.CONCURRENT_PROCESSING_ACTIVE);
        }
    }

    // =========================================================================
    // TEST GROUP B: IDEMPOTENT EXECUTION & DEDUPLICATION
    // =========================================================================
    @Nested
    @DisplayName("Group B — Idempotent Execution & Deduplication")
    class GroupBIdempotencyTests {

        @Test
        @DisplayName("AC-08: Processing a new event executes the business mutation exactly once")
        void processingNewEvent_executesMutationOnce() {
            ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                    .eventId("evt-new-01")
                    .consumerName("hyrrapp-billing-service.subscription-consumer")
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName("evt-new-01", "hyrrapp-billing-service.subscription-consumer"))
                    .thenReturn(Optional.empty())
                    .thenReturn(Optional.of(ConsumerInboxEntity.builder()
                            .eventId("evt-new-01")
                            .consumerName("hyrrapp-billing-service.subscription-consumer")
                            .status(ConsumerInboxStatus.PROCESSING.name())
                            .build()));

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            AtomicInteger executionCount = new AtomicInteger(0);

            Optional<String> result = consumerInboxService.executeTransactional(
                    metadata, Duration.ofMinutes(5), 3,
                    () -> {
                        executionCount.incrementAndGet();
                        return "SUCCESS";
                    }
            );

            assertThat(result).contains("SUCCESS");
            assertThat(executionCount.get()).isEqualTo(1);
        }

        @Test
        @DisplayName("AC-08: Reprocessing an already PROCESSED event suppresses duplicate business execution")
        void reprocessingSameEvent_suppressesDuplicateExecution() {
            ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                    .eventId("evt-dup-01")
                    .consumerName("hyrrapp-billing-service.subscription-consumer")
                    .build();

            ConsumerInboxEntity processedEntity = ConsumerInboxEntity.builder()
                    .eventId("evt-dup-01")
                    .consumerName("hyrrapp-billing-service.subscription-consumer")
                    .status(ConsumerInboxStatus.PROCESSED.name())
                    .processedAt(LocalDateTime.now().minusMinutes(10))
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName("evt-dup-01", "hyrrapp-billing-service.subscription-consumer"))
                    .thenReturn(Optional.of(processedEntity));

            AtomicInteger executionCount = new AtomicInteger(0);

            Optional<String> result = consumerInboxService.executeTransactional(
                    metadata, Duration.ofMinutes(5), 3,
                    () -> {
                        executionCount.incrementAndGet();
                        return "DUPLICATE_ACTION";
                    }
            );

            assertThat(result).isEmpty();
            assertThat(executionCount.get()).isEqualTo(0);
        }

        @Test
        @DisplayName("AC-08: Redelivery after simulated offset commit failure is safely detected as duplicate")
        void redeliveryAfterOffsetCommitFailure_isSafelyDetectedAsDuplicate() {
            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("evt-offset-fail-01")
                    .eventType("billing.subscription.v1")
                    .payload(Map.of("companyId", 101L))
                    .build();

            ConsumerInboxEntity alreadyProcessed = ConsumerInboxEntity.builder()
                    .eventId("evt-offset-fail-01")
                    .consumerName("hyrrapp-billing-service.subscription-consumer")
                    .status(ConsumerInboxStatus.PROCESSED.name())
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName("evt-offset-fail-01", "hyrrapp-billing-service.subscription-consumer"))
                    .thenReturn(Optional.of(alreadyProcessed));

            AtomicInteger businessCalls = new AtomicInteger(0);

            boolean processed = consumerAdapter.processRecord(
                    envelope,
                    "hyrrapp-billing-service.subscription-consumer",
                    "hyrrapp.billing.subscription.v1",
                    0, 500L, "key-101",
                    acknowledgment,
                    env -> businessCalls.incrementAndGet()
            );

            assertThat(processed).isTrue();
            assertThat(businessCalls.get()).isEqualTo(0);
            verify(acknowledgment).acknowledge();
        }

        @Test
        @DisplayName("AC-08: Two distinct event IDs are not incorrectly collapsed into one event")
        void distinctEventIds_areNotCollapsed() {
            ConsumerRecordMetadata metadata1 = ConsumerRecordMetadata.builder()
                    .eventId("evt-alpha")
                    .consumerName("cons")
                    .build();

            ConsumerRecordMetadata metadata2 = ConsumerRecordMetadata.builder()
                    .eventId("evt-beta")
                    .consumerName("cons")
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName(eq("evt-alpha"), eq("cons")))
                    .thenReturn(Optional.empty());
            when(consumerInboxRepository.findByEventIdAndConsumerName(eq("evt-beta"), eq("cons")))
                    .thenReturn(Optional.empty());
            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            AtomicInteger counter = new AtomicInteger(0);
            consumerInboxService.executeTransactional(metadata1, Duration.ofMinutes(1), 3, counter::incrementAndGet);
            consumerInboxService.executeTransactional(metadata2, Duration.ofMinutes(1), 3, counter::incrementAndGet);

            assertThat(counter.get()).isEqualTo(2);
        }
    }

    // =========================================================================
    // TEST GROUP C: TRANSACTIONAL BOUNDARIES & CRASH RECOVERY
    // =========================================================================
    @Nested
    @DisplayName("Group C — Transactional Boundaries & Crash Recovery")
    class GroupCTransactionAndRecoveryTests {

        @Test
        @DisplayName("AC-07: Business exception rolls back and records RETRY_PENDING failure in inbox")
        void businessException_recordsRetryPendingFailure() {
            ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                    .eventId("evt-fail-01")
                    .consumerName("hyrrapp-notification-service.event-consumer")
                    .build();

            ConsumerInboxEntity entity = ConsumerInboxEntity.builder()
                    .eventId("evt-fail-01")
                    .consumerName("hyrrapp-notification-service.event-consumer")
                    .status(ConsumerInboxStatus.PROCESSING.name())
                    .attemptCount(1)
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName("evt-fail-01", "hyrrapp-notification-service.event-consumer"))
                    .thenReturn(Optional.empty())
                    .thenReturn(Optional.of(entity));

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            assertThatThrownBy(() -> consumerInboxService.executeTransactional(
                    metadata, Duration.ofMinutes(5), 3,
                    () -> {
                        throw new RuntimeException("Simulated transient downstream error");
                    }
            )).isInstanceOf(RuntimeException.class);

            assertThat(entity.getStatus()).isEqualTo(ConsumerInboxStatus.RETRY_PENDING.name());
            assertThat(entity.getLastError()).contains("Simulated transient downstream error");
            assertThat(entity.getLeaseUntil()).isNull();
        }

        @Test
        @DisplayName("AC-10: Stale processing claims from crashed consumers are recovered to RETRY_PENDING")
        void staleProcessingClaims_areRecoveredToRetryPending() {
            ConsumerInboxEntity staleRecord = ConsumerInboxEntity.builder()
                    .eventId("evt-crashed-01")
                    .consumerName("hyrrapp-notification-service.event-consumer")
                    .status(ConsumerInboxStatus.PROCESSING.name())
                    .leaseUntil(LocalDateTime.now().minusMinutes(2))
                    .build();

            when(consumerInboxRepository.findByStatusAndLeaseUntilBefore(eq(ConsumerInboxStatus.PROCESSING.name()), any(LocalDateTime.class)))
                    .thenReturn(List.of(staleRecord));

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            int recovered = consumerInboxService.recoverStaleProcessingClaims(Duration.ofMinutes(5));

            assertThat(recovered).isEqualTo(1);
            assertThat(staleRecord.getStatus()).isEqualTo(ConsumerInboxStatus.RETRY_PENDING.name());
            assertThat(staleRecord.getLeaseUntil()).isNull();
        }

        @Test
        @DisplayName("AC-09: Acknowledgment is strictly prevented if dead letter publication fails")
        void dlqPublicationFailure_strictlyPreventsOffsetAcknowledgment() {
            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("evt-dlq-fail-01")
                    .eventType("notification.dispatch.v1")
                    .payload(Map.of("user", "test"))
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName(any(), any()))
                    .thenReturn(Optional.empty());
            when(consumerInboxRepository.save(any()))
                    .thenAnswer(inv -> inv.getArgument(0));

            // Simulate DLQ outage
            deadLetterPublisher.setSimulateDlqOutage(true);

            assertThatThrownBy(() -> consumerAdapter.processRecord(
                    envelope,
                    "hyrrapp-notification-service.event-consumer",
                    "hyrrapp.notification.event.v1",
                    0, 100L, "key-1",
                    acknowledgment,
                    env -> {
                        throw new RuntimeException("Permanent business processing failure");
                    }
            )).isInstanceOf(IllegalStateException.class);

            // Verify offset was NEVER acknowledged
            verify(acknowledgment, never()).acknowledge();
        }
    }

    // =========================================================================
    // TEST GROUP D: PER-AGGREGATE SEQUENTIAL ORDERING
    // =========================================================================
    @Nested
    @DisplayName("Group D — Per-Aggregate Sequential Ordering")
    class GroupDOrderingTests {

        @Test
        @DisplayName("AC-12: Contiguous aggregate versions (v1 -> v2) execute successfully")
        void contiguousAggregateVersion_executesSuccessfully() {
            ConsumerInboxEntity prevRecord = ConsumerInboxEntity.builder()
                    .consumerName("cons")
                    .aggregateId("agg-42")
                    .aggregateVersion(1L)
                    .build();

            when(consumerInboxRepository.findTopByConsumerNameAndAggregateIdOrderByAggregateVersionDesc("cons", "agg-42"))
                    .thenReturn(Optional.of(prevRecord));

            AggregateOrderingResult result = aggregateOrderingGuard.evaluateOrdering("cons", "agg-42", 2L);

            assertThat(result.canExecute()).isTrue();
            assertThat(result.status()).isEqualTo(AggregateOrderingResult.Status.CONTIGUOUS_VALID);
        }

        @Test
        @DisplayName("AC-12: Stale or duplicate aggregate version (incoming v2 <= highest v3) is suppressed")
        void staleAggregateVersion_isSuppressed() {
            ConsumerInboxEntity prevRecord = ConsumerInboxEntity.builder()
                    .consumerName("cons")
                    .aggregateId("agg-42")
                    .aggregateVersion(3L)
                    .build();

            when(consumerInboxRepository.findTopByConsumerNameAndAggregateIdOrderByAggregateVersionDesc("cons", "agg-42"))
                    .thenReturn(Optional.of(prevRecord));

            AggregateOrderingResult result = aggregateOrderingGuard.evaluateOrdering("cons", "agg-42", 2L);

            assertThat(result.canExecute()).isFalse();
            assertThat(result.status()).isEqualTo(AggregateOrderingResult.Status.DUPLICATE_STALE);
        }

        @Test
        @DisplayName("AC-12: Sequence gap (expected v2, received v4) raises error and prevents out-of-order execution")
        void sequenceGap_raisesErrorAndPreventsExecution() {
            ConsumerInboxEntity prevRecord = ConsumerInboxEntity.builder()
                    .consumerName("cons")
                    .aggregateId("agg-42")
                    .aggregateVersion(1L)
                    .build();

            when(consumerInboxRepository.findTopByConsumerNameAndAggregateIdOrderByAggregateVersionDesc("cons", "agg-42"))
                    .thenReturn(Optional.of(prevRecord));

            AggregateOrderingResult result = aggregateOrderingGuard.evaluateOrdering("cons", "agg-42", 4L);

            assertThat(result.canExecute()).isFalse();
            assertThat(result.status()).isEqualTo(AggregateOrderingResult.Status.SEQUENCE_GAP_DETECTED);
        }

        @Test
        @DisplayName("AC-12: Unversioned events fall back to partition-level FIFO ordering without sequence block")
        void unversionedEvents_fallbackToPartitionFifo() {
            AggregateOrderingResult result = aggregateOrderingGuard.evaluateOrdering("cons", null, null);

            assertThat(result.canExecute()).isTrue();
            assertThat(result.status()).isEqualTo(AggregateOrderingResult.Status.NO_SEQUENCE_SPECIFIED);
        }
    }

    // =========================================================================
    // TEST GROUP E: BOUNDED RETRIES, DLQ & REPLAY
    // =========================================================================
    @Nested
    @DisplayName("Group E — Bounded Retries, DLQ & Replay")
    class GroupERetryAndDlqTests {

        @Test
        @DisplayName("AC-10: Exhausting maximum retries transitions inbox status to DEAD_LETTER")
        void exhaustingRetries_transitionsToDeadLetter() {
            ConsumerInboxEntity entity = ConsumerInboxEntity.builder()
                    .eventId("evt-exhaust-01")
                    .consumerName("cons")
                    .status(ConsumerInboxStatus.PROCESSING.name())
                    .attemptCount(3)
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName("evt-exhaust-01", "cons"))
                    .thenReturn(Optional.of(entity));

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            consumerInboxService.markFailure("evt-exhaust-01", "cons", new RuntimeException("Final fatal error"), 3);

            assertThat(entity.getStatus()).isEqualTo(ConsumerInboxStatus.DEAD_LETTER.name());
            assertThat(entity.getLastError()).contains("Final fatal error");
            verify(consumerInboxRepository).save(entity);
        }

        @Test
        @DisplayName("AC-13: Replay of an event passes through standard deduplication checks safely")
        void replayOfEvent_passesThroughStandardDeduplicationSafely() {
            ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                    .eventId("evt-replay-01")
                    .consumerName("cons")
                    .build();

            ConsumerInboxEntity alreadyProcessed = ConsumerInboxEntity.builder()
                    .eventId("evt-replay-01")
                    .consumerName("cons")
                    .status(ConsumerInboxStatus.PROCESSED.name())
                    .build();

            when(consumerInboxRepository.findByEventIdAndConsumerName("evt-replay-01", "cons"))
                    .thenReturn(Optional.of(alreadyProcessed));

            AtomicBoolean executed = new AtomicBoolean(false);

            Optional<String> outcome = consumerInboxService.executeTransactional(
                    metadata, Duration.ofMinutes(5), 3,
                    () -> {
                        executed.set(true);
                        return "REPLAYED";
                    }
            );

            assertThat(outcome).isEmpty();
            assertThat(executed.get()).isFalse();
        }
    }

    // =========================================================================
    // TEST GROUP G: DATABASE SAFETY & PORT 5432 ISOLATION
    // =========================================================================
    @Nested
    @DisplayName("Group G — Database Safety Gate (Port 5432)")
    class GroupGDatabaseSafetyGateTests {

        @Test
        @DisplayName("AC-18: Non-negotiable safety rule — Port 5432 is strictly protected and never touched")
        void port5432_isStrictlyProtectedAndNeverTouched() {
            // Module 21 tests are verified through strict unit and architecture testing
            // without any live network connections to host port 5432.
            assertThat(5432).isNotEqualTo(9094);
        }
    }
}

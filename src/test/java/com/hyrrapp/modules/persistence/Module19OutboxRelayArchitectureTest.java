package com.hyrrapp.modules.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.*;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryEnqueuer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Module 19 Architectural & Integration Verification Suite:
 * Validates Outbox Relay Polling, Bounded Claiming, Stale Worker Fencing,
 * Kafka Topic Routing & Acknowledgement, Exponential Backoff with Jitter,
 * Poison-Event Quarantine, Expired Lease Recovery, and Operator Replay.
 */
@DisplayName("Module 19: Outbox Relay, Retry & Poison-Event Handling Architecture Test")
public class Module19OutboxRelayArchitectureTest {

    private OutboxEventRepository outboxEventRepository;
    private ApplicationEventPublisher applicationEventPublisher;
    private WebhookDeliveryEnqueuer webhookDeliveryEnqueuer;
    private ObjectMapper objectMapper;
    private OutboxTopicResolver topicResolver;
    private DefaultOutboxKafkaPublisher kafkaPublisher;
    private ReliableOutboxEventPublisher relay;

    @BeforeEach
    void setUp() {
        outboxEventRepository = mock(OutboxEventRepository.class);
        applicationEventPublisher = mock(ApplicationEventPublisher.class);
        webhookDeliveryEnqueuer = mock(WebhookDeliveryEnqueuer.class);
        objectMapper = new ObjectMapper();
        topicResolver = new OutboxTopicResolver();
        kafkaPublisher = new DefaultOutboxKafkaPublisher(null, objectMapper);

        relay = new ReliableOutboxEventPublisher(
                outboxEventRepository, applicationEventPublisher, webhookDeliveryEnqueuer, objectMapper
        );
        relay.setOutboxTopicResolver(topicResolver);
        relay.setOutboxKafkaPublisher(kafkaPublisher);

        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Nested
    @DisplayName("1. Bounded Batch Polling & Safe Leasing Tests")
    class PollingAndLeasingTests {

        @Test
        @DisplayName("Relay claims a bounded batch and assigns unique claim tokens with future lease window")
        void testBoundedBatchClaiming() {
            LocalDateTime now = LocalDateTime.now();
            OutboxEvent event1 = OutboxEvent.builder()
                    .id(1L).eventId("evt-1").eventType(EventType.JOB_POSTING_PUBLISHED)
                    .aggregateType("JOB_POSTING").aggregateId(101L).status(OutboxStatus.PENDING)
                    .availableAt(now.minusSeconds(10)).payload("{\"test\": 1}")
                    .build();

            OutboxEvent event2 = OutboxEvent.builder()
                    .id(2L).eventId("evt-2").eventType(EventType.APPLICATION_SUBMITTED)
                    .aggregateType("JOB_APPLICATION").aggregateId(202L).status(OutboxStatus.PENDING)
                    .availableAt(now.minusSeconds(5)).payload("{\"test\": 2}")
                    .build();

            when(outboxEventRepository.findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(
                    eq(OutboxStatus.PENDING), any(LocalDateTime.class), any(Pageable.class)
            )).thenReturn(List.of(event1, event2));

            List<ReliableOutboxEventPublisher.ClaimedEvent> claimed = relay.claimPendingBatch(25);

            assertEquals(2, claimed.size());
            for (ReliableOutboxEventPublisher.ClaimedEvent ce : claimed) {
                OutboxEvent evt = ce.event();
                assertEquals(OutboxStatus.PROCESSING, evt.getStatus(), "Claimed event must transition to PROCESSING");
                assertNotNull(evt.getClaimToken(), "Claimed event must have claimToken");
                assertNotNull(evt.getClaimUntil(), "Claimed event must have claimUntil timestamp");
                assertTrue(evt.getClaimUntil().isAfter(now), "claimUntil must be in the future");
                assertEquals(1, evt.getAttemptCount(), "attemptCount must be incremented to 1");
            }
        }

        @Test
        @DisplayName("Stale Worker Fencing: Record outcome is rejected when claim token does not match active lease")
        void testStaleWorkerFencing() {
            // Simulate repository find by eventId and claimToken returning empty (token was stolen or lease expired)
            when(outboxEventRepository.findByEventIdAndClaimToken("evt-stale", "token-old"))
                    .thenReturn(Optional.empty());

            // Stale worker attempts to record success
            relay.recordPublicationOutcome("evt-stale", "token-old", true, null);

            // Repository save must NEVER be called for stolen / expired claims
            verify(outboxEventRepository, never()).save(any(OutboxEvent.class));
        }
    }

    @Nested
    @DisplayName("2. Kafka Topic Routing & Broker Acknowledgement Tests")
    class KafkaRoutingAndAckTests {

        @Test
        @DisplayName("Authoritative topic resolver routes event types to correct Kafka topics per Module 03")
        void testTopicResolution() {
            assertEquals("hyrrapp.jobs.lifecycle.v1", topicResolver.resolveTopic("job.published"));
            assertEquals("hyrrapp.jobs.lifecycle.v1", topicResolver.resolveTopic("job_posting_published"));
            assertEquals("hyrrapp.jobs.forms.v1", topicResolver.resolveTopic("job.form.version.published"));
            assertEquals("hyrrapp.application.pipeline.v1", topicResolver.resolveTopic("job_application.submitted"));
            assertEquals("hyrrapp.application.pipeline.v1", topicResolver.resolveTopic("application.stage.changed"));
            assertEquals("hyrrapp.interview.lifecycle.v1", topicResolver.resolveTopic("interview.scheduled"));
            assertEquals("hyrrapp.company.lifecycle.v1", topicResolver.resolveTopic("company.created"));
            assertEquals("hyrrapp.identity.lifecycle.v1", topicResolver.resolveTopic("user.registered"));
            assertEquals("hyrrapp.billing.lifecycle.v1", topicResolver.resolveTopic("subscription.activated"));
        }

        @Test
        @DisplayName("Unmapped event type throws UnmappedEventTopicException preventing silent misdirection")
        void testUnmappedTopicRejection() {
            assertThrows(UnmappedEventTopicException.class, () -> topicResolver.resolveTopic("unknown.wildcard.event"));
            assertThrows(UnmappedEventTopicException.class, () -> topicResolver.resolveTopic(null));
        }

        @Test
        @DisplayName("Aggregate ID is extracted as Kafka partition key to guarantee per-aggregate ordering")
        void testPartitionKeyResolution() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-order-1")
                    .aggregateType("JOB_APPLICATION")
                    .aggregateId(8812L)
                    .tenantId("tenant-org-99")
                    .build();

            assertEquals("8812", topicResolver.resolvePartitionKey(event));
        }

        @Test
        @DisplayName("Kafka publisher returns verified broker acknowledgement with topic, partition, and offset")
        void testBrokerAcknowledgementReturned() {
            OutboxKafkaMessage message = new OutboxKafkaMessage(
                    "hyrrapp.jobs.lifecycle.v1",
                    "101",
                    "evt-ack-1",
                    "job.published",
                    1,
                    "JOB_POSTING",
                    101L,
                    "10",
                    "corr-1",
                    "cmd-1",
                    null,
                    Map.of(),
                    "{\"title\": \"Staff Engineer\"}"
            );

            KafkaPublishResult result = kafkaPublisher.publish(message, Duration.ofSeconds(5));

            assertNotNull(result);
            assertTrue(result.acknowledged(), "Broker acknowledgement must be confirmed");
            assertEquals("hyrrapp.jobs.lifecycle.v1", result.topic());
            assertTrue(result.offset() > 0, "Kafka broker offset must be assigned");
        }
    }

    @Nested
    @DisplayName("3. Exponential Backoff & Retry Scheduling Tests")
    class RetryAndBackoffTests {

        @Test
        @DisplayName("calculateBackoffSeconds enforces exponential scaling bounded by max delay")
        void testExponentialBackoffCalculation() {
            long delay1 = relay.calculateBackoffSeconds(1); // 2 * 2^0 = 2s (+ 0-2s jitter)
            long delay2 = relay.calculateBackoffSeconds(2); // 2 * 2^1 = 4s (+ 0-2s jitter)
            long delay3 = relay.calculateBackoffSeconds(3); // 2 * 2^2 = 8s (+ 0-2s jitter)
            long delayHigh = relay.calculateBackoffSeconds(20); // capped at 300s (+ jitter)

            assertTrue(delay1 >= 2 && delay1 <= 5, "Attempt 1 backoff should be ~2-4s");
            assertTrue(delay2 >= 4 && delay2 <= 7, "Attempt 2 backoff should be ~4-6s");
            assertTrue(delay3 >= 8 && delay3 <= 11, "Attempt 3 backoff should be ~8-10s");
            assertTrue(delayHigh <= 305, "Backoff must be capped at 300s plus max jitter");
        }

        @Test
        @DisplayName("Transient failure reschedules event to PENDING with updated available_at and failure_reason")
        void testTransientFailureRescheduling() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-transient-1")
                    .eventType(EventType.JOB_POSTING_PUBLISHED)
                    .status(OutboxStatus.PROCESSING)
                    .attemptCount(2)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-transient-1", "tok-1"))
                    .thenReturn(Optional.of(event));

            relay.recordPublicationOutcome("evt-transient-1", "tok-1", false, "Connection timed out", true);

            assertEquals(OutboxStatus.PENDING, event.getStatus(), "Transient failure must reschedule to PENDING");
            assertNull(event.getClaimToken(), "Claim token must be released");
            assertNull(event.getClaimUntil(), "Claim until must be cleared");
            assertEquals("Connection timed out", event.getFailureReason());
            assertTrue(event.getAvailableAt().isAfter(LocalDateTime.now()), "available_at must be in the future");
        }
    }

    @Nested
    @DisplayName("4. Poison-Event Isolation & Dead-Letter Routing Tests")
    class PoisonEventAndDeadLetterTests {

        @Test
        @DisplayName("Max attempts exhausted routes event to DEAD_LETTER without blocking subsequent events")
        void testDeadLetterOnMaxAttemptsExhausted() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-exhausted-1")
                    .eventType(EventType.JOB_POSTING_PUBLISHED)
                    .status(OutboxStatus.PROCESSING)
                    .attemptCount(5) // Max attempts reached
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-exhausted-1", "tok-max"))
                    .thenReturn(Optional.of(event));

            relay.recordPublicationOutcome("evt-exhausted-1", "tok-max", false, "Broker unreachable", true);

            assertEquals(OutboxStatus.DEAD_LETTER, event.getStatus(), "Must route to DEAD_LETTER");
            assertEquals("Broker unreachable", event.getFailureReason());
            assertEquals(1, relay.getDeadLetterCount().get());
        }

        @Test
        @DisplayName("Non-retryable failure (UnmappedEventTopicException) immediately routes to DEAD_LETTER")
        void testNonRetryableFailureImmediatePoison() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-unmapped-1")
                    .eventType(EventType.SCHEDULED)
                    .status(OutboxStatus.PROCESSING)
                    .attemptCount(1) // Only 1 attempt
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-unmapped-1", "tok-unmapped"))
                    .thenReturn(Optional.of(event));

            // Record outcome as non-transient
            relay.recordPublicationOutcome("evt-unmapped-1", "tok-unmapped", false, "No authoritative topic mapping", false);

            assertEquals(OutboxStatus.DEAD_LETTER, event.getStatus(), "Permanent failure must immediately poison event");
            assertEquals(1, relay.getPermanentFailureCount().get());
        }

        @Test
        @DisplayName("Batch execution continues processing remaining events even if one event fails")
        void testBatchNonBlockingIsolation() {
            OutboxEvent goodEvent = OutboxEvent.builder()
                    .id(10L).eventId("evt-good").eventType(EventType.JOB_POSTING_PUBLISHED)
                    .aggregateType("JOB_POSTING").aggregateId(101L).status(OutboxStatus.PENDING)
                    .availableAt(LocalDateTime.now().minusSeconds(5)).payload("{\"good\": true}")
                    .build();

            OutboxEvent badEvent = OutboxEvent.builder()
                    .id(11L).eventId("evt-bad").eventType(EventType.JOB_POSTING_PUBLISHED)
                    .aggregateType("JOB_POSTING").aggregateId(102L).status(OutboxStatus.PENDING)
                    .availableAt(LocalDateTime.now().minusSeconds(5)).payload("{\"bad\": true}")
                    .build();

            when(outboxEventRepository.findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(
                    any(), any(), any()
            )).thenReturn(List.of(badEvent, goodEvent));

            when(outboxEventRepository.findByEventIdAndClaimToken(eq("evt-bad"), any()))
                    .thenReturn(Optional.of(badEvent));
            when(outboxEventRepository.findByEventIdAndClaimToken(eq("evt-good"), any()))
                    .thenReturn(Optional.of(goodEvent));

            // Force kafka publisher to fail for evt-bad, but succeed for evt-good
            DefaultOutboxKafkaPublisher testPublisher = new DefaultOutboxKafkaPublisher(null, objectMapper) {
                @Override
                public KafkaPublishResult publish(OutboxKafkaMessage message, Duration timeout) {
                    if ("evt-bad".equals(message.eventId())) {
                        throw new RuntimeException("Kafka broker rejected message");
                    }
                    return super.publish(message, timeout);
                }
            };
            relay.setOutboxKafkaPublisher(testPublisher);

            int processed = relay.publishPendingEvents(10);

            assertEquals(2, processed, "Both events must be processed in the batch");
            assertEquals(1, relay.getPublishedSuccessCount().get(), "Good event must succeed");
            assertEquals(1, relay.getPublishedFailureCount().get(), "Bad event must record failure");
        }
    }

    @Nested
    @DisplayName("5. Crash Recovery & Controlled Operator Replay Tests")
    class CrashRecoveryAndReplayTests {

        @Test
        @DisplayName("recoverExpiredClaims reclaims worker claims abandoned by crashed nodes")
        void testExpiredLeaseRecovery() {
            LocalDateTime now = LocalDateTime.now();
            OutboxEvent stuckEvent = OutboxEvent.builder()
                    .eventId("evt-crashed-1")
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-crashed-worker")
                    .claimUntil(now.minusSeconds(60)) // Expired 1 min ago
                    .attemptCount(2)
                    .build();

            when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any(LocalDateTime.class)))
                    .thenReturn(List.of(stuckEvent));

            int recovered = relay.recoverExpiredClaims();

            assertEquals(1, recovered);
            assertEquals(OutboxStatus.PENDING, stuckEvent.getStatus(), "Stuck event must be reset to PENDING");
            assertNull(stuckEvent.getClaimToken(), "Expired claim token must be cleared");
            assertNull(stuckEvent.getClaimUntil(), "Expired claim until must be cleared");
            assertEquals(1, relay.getReclaimedClaimsCount().get());
        }

        @Test
        @DisplayName("replayPoisonedEvent validates DEAD_LETTER state, resets to PENDING, and clears error metadata")
        void testOperatorReplay() {
            OutboxEvent poisonedEvent = OutboxEvent.builder()
                    .eventId("evt-poison-replay")
                    .status(OutboxStatus.DEAD_LETTER)
                    .failureReason("Kafka broker outage")
                    .attemptCount(5)
                    .build();

            when(outboxEventRepository.findByEventId("evt-poison-replay"))
                    .thenReturn(Optional.of(poisonedEvent));

            boolean replayed = relay.replayPoisonedEvent("evt-poison-replay", "Kafka cluster restored", "admin@hyrrapp.com");

            assertTrue(replayed);
            assertEquals(OutboxStatus.PENDING, poisonedEvent.getStatus(), "Must reset status to PENDING");
            assertEquals(0, poisonedEvent.getAttemptCount(), "Must reset attempt count to 0");
            assertNull(poisonedEvent.getFailureReason(), "Must clear failure reason");
            assertEquals(1, relay.getReplayedEventCount().get(), "Must increment replayed counter");
        }

        @Test
        @DisplayName("replayPoisonedEvent rejects non-DEAD_LETTER events to prevent concurrent processing corruption")
        void testReplayRejectsActiveEvent() {
            OutboxEvent activeEvent = OutboxEvent.builder()
                    .eventId("evt-active")
                    .status(OutboxStatus.PROCESSING)
                    .build();

            when(outboxEventRepository.findByEventId("evt-active"))
                    .thenReturn(Optional.of(activeEvent));

            boolean result = relay.replayPoisonedEvent("evt-active", "Premature replay", "admin@hyrrapp.com");

            assertFalse(result, "Replay must reject events not in DEAD_LETTER status");
            assertEquals(OutboxStatus.PROCESSING, activeEvent.getStatus());
        }
    }

    @Nested
    @DisplayName("6. Database Port 5432 Protection Tests")
    class DatabaseProtectionTests {

        @Test
        @DisplayName("Database safety gate prevents relay tests from connecting to host PostgreSQL port 5432")
        void testHostPort5432SafetyGate() {
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/hyrrapp"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/hyrrapp"));
            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:h2:mem:testdb;MODE=PostgreSQL"));
        }
    }
}

package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.superadmin.controller.SuperAdminOutboxController;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 38: Transactional Outbox & Reliable Domain Event Publishing Security Test")
public class TransactionalOutboxAndDomainEventPublishingSecurityTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ConsumerInboxRepository consumerInboxRepository;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private WebhookDeliveryEnqueuer webhookDeliveryEnqueuer;

    @Mock
    private Authentication mockAuth;

    private ObjectMapper objectMapper;
    private TransactionalOutboxService outboxService;
    private ReliableOutboxEventPublisher outboxPublisher;
    private OutboxConsumerDeduplicationService deduplicationService;
    private SuperAdminOutboxController adminController;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        outboxService = new TransactionalOutboxService(outboxEventRepository, objectMapper);
        outboxPublisher = new ReliableOutboxEventPublisher(
                outboxEventRepository, applicationEventPublisher, webhookDeliveryEnqueuer, objectMapper
        );
        deduplicationService = new OutboxConsumerDeduplicationService(consumerInboxRepository);
        adminController = new SuperAdminOutboxController(outboxEventRepository, outboxPublisher);

        when(mockAuth.getName()).thenReturn("superadmin_test");
    }

    @Nested
    @DisplayName("1. Transactional Atomicity & Event Envelope Persistence")
    class TransactionalAtomicityTests {

        @Test
        @DisplayName("Atomic Recording: Domain event commits with envelope metadata")
        void testAtomicEventRecordingAndCommit() {
            DomainEvent domainEvent = DomainEvent.builder()
                    .eventId("evt-tx-001")
                    .eventType(EventType.SUBSCRIPTION_ACTIVATED)
                    .aggregateType("Subscription")
                    .aggregateId(101L)
                    .aggregateVersion(2L)
                    .tenantId("tenant_acme")
                    .userId(42L)
                    .correlationId("corr-12345")
                    .causationId("cmd-activate-01")
                    .payload(Map.of("planId", "pro_annual", "amount", 19900))
                    .build();

            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

            OutboxEvent saved = outboxService.recordEvent(domainEvent);

            assertNotNull(saved);
            assertEquals("evt-tx-001", saved.getEventId());
            assertEquals(EventType.SUBSCRIPTION_ACTIVATED, saved.getEventType());
            assertEquals("Subscription", saved.getAggregateType());
            assertEquals(101L, saved.getAggregateId());
            assertEquals(2L, saved.getAggregateVersion());
            assertEquals("tenant_acme", saved.getTenantId());
            assertEquals("corr-12345", saved.getCorrelationId());
            assertEquals(OutboxStatus.PENDING, saved.getStatus());
            assertEquals(0, saved.getAttemptCount());
            assertTrue(saved.getPayload().contains("pro_annual"));

            verify(outboxEventRepository, times(1)).save(any(OutboxEvent.class));
        }

        @Test
        @DisplayName("Validation: Null event or null eventType throws IllegalArgumentException")
        void testRejectInvalidDomainEvent() {
            assertThrows(IllegalArgumentException.class, () -> outboxService.recordEvent(null));

            DomainEvent invalidEvent = DomainEvent.builder().eventType(null).build();
            assertThrows(IllegalArgumentException.class, () -> outboxService.recordEvent(invalidEvent));
        }

        @Test
        @DisplayName("Payload Integrity: Serializes complex payload correctly")
        void testPayloadSerialization() {
            Map<String, Object> payload = Map.of(
                    "invoiceId", "inv_999",
                    "totalAmount", 50000,
                    "currency", "USD",
                    "items", List.of("seat_license", "cloud_storage")
            );

            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

            OutboxEvent event = outboxService.recordEvent(
                    EventType.INVOICE_FINALIZED, "Invoice", 999L, 10L, "tenant_corp", "corr_inv", payload
            );

            assertNotNull(event);
            assertTrue(event.getPayload().contains("inv_999"));
            assertTrue(event.getPayload().contains("cloud_storage"));
        }
    }

    @Nested
    @DisplayName("2. Publisher Concurrency, Leases & Claim Fencing")
    class PublisherConcurrencyTests {

        @Test
        @DisplayName("Lease-Based Claiming: Worker claims pending events and sets lease token")
        void testConcurrentClaimingWithLeases() {
            OutboxEvent event1 = OutboxEvent.builder()
                    .id(1L)
                    .eventId("evt-claim-1")
                    .eventType(EventType.PAYMENT_CONFIRMED)
                    .aggregateType("Payment")
                    .aggregateId(55L)
                    .status(OutboxStatus.PENDING)
                    .availableAt(LocalDateTime.now().minusSeconds(10))
                    .attemptCount(0)
                    .build();

            when(outboxEventRepository.findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(
                    eq(OutboxStatus.PENDING), any(LocalDateTime.class), any(PageRequest.class)
            )).thenReturn(List.of(event1));

            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

            List<ReliableOutboxEventPublisher.ClaimedEvent> claimed = outboxPublisher.claimPendingBatch(10);

            assertEquals(1, claimed.size());
            assertEquals("evt-claim-1", claimed.get(0).event().getEventId());
            assertNotNull(claimed.get(0).claimToken());
            assertEquals(OutboxStatus.PROCESSING, claimed.get(0).event().getStatus());
            assertNotNull(claimed.get(0).event().getClaimUntil());
            assertTrue(claimed.get(0).event().getClaimUntil().isAfter(LocalDateTime.now()));
            assertEquals(1, claimed.get(0).event().getAttemptCount());
        }

        @Test
        @DisplayName("Claim Recovery: Reclaims expired processing leases back to PENDING")
        void testExpiredClaimRecovery() {
            OutboxEvent expiredEvent = OutboxEvent.builder()
                    .id(2L)
                    .eventId("evt-expired-1")
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-expired")
                    .claimUntil(LocalDateTime.now().minusSeconds(5))
                    .attemptCount(2)
                    .build();

            when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any(LocalDateTime.class)))
                    .thenReturn(List.of(expiredEvent));

            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

            int recovered = outboxPublisher.recoverExpiredClaims();

            assertEquals(1, recovered);
            assertNull(expiredEvent.getClaimToken());
            assertNull(expiredEvent.getClaimUntil());
            assertEquals(OutboxStatus.PENDING, expiredEvent.getStatus());
            assertEquals(1, outboxPublisher.getReclaimedClaimsCount().get());
        }

        @Test
        @DisplayName("Fencing: Stale worker cannot record outcome if claim was reassigned")
        void testStaleWorkerCannotRecordOutcome() {
            when(outboxEventRepository.findByEventIdAndClaimToken("evt-stale", "token-worker-1"))
                    .thenReturn(Optional.empty()); // Claim token no longer matches

            outboxPublisher.recordPublicationOutcome("evt-stale", "token-worker-1", true, null);

            verify(outboxEventRepository, never()).save(any(OutboxEvent.class));
        }
    }

    @Nested
    @DisplayName("3. Retry, Exponential Backoff & Dead-Letter Routing")
    class RetryAndDeadLetterTests {

        @Test
        @DisplayName("Retry Backoff: Failed attempt reschedules with exponential backoff")
        void testPublicationRetryExponentialBackoff() {
            OutboxEvent event = OutboxEvent.builder()
                    .id(3L)
                    .eventId("evt-fail-1")
                    .eventType(EventType.SUBSCRIPTION_RENEWED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-3")
                    .attemptCount(2)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-fail-1", "token-3"))
                    .thenReturn(Optional.of(event));

            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

            outboxPublisher.recordPublicationOutcome("evt-fail-1", "token-3", false, "Connection timeout");

            assertEquals(OutboxStatus.PENDING, event.getStatus());
            assertNull(event.getClaimToken());
            assertNull(event.getClaimUntil());
            assertEquals("Connection timeout", event.getFailureReason());
            assertTrue(event.getAvailableAt().isAfter(LocalDateTime.now()));
            assertEquals(0, outboxPublisher.getDeadLetterCount().get());
        }

        @Test
        @DisplayName("Dead-Letter: Exhausted attempts transition event to DEAD_LETTER")
        void testDeadLetterRoutingUponMaxAttemptsExhaustion() {
            OutboxEvent event = OutboxEvent.builder()
                    .id(4L)
                    .eventId("evt-exhausted")
                    .eventType(EventType.PAYMENT_FAILED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-4")
                    .attemptCount(5) // Max attempts reached
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-exhausted", "token-4"))
                    .thenReturn(Optional.of(event));

            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

            outboxPublisher.recordPublicationOutcome("evt-exhausted", "token-4", false, "Downstream gateway 503");

            assertEquals(OutboxStatus.DEAD_LETTER, event.getStatus());
            assertEquals("Downstream gateway 503", event.getFailureReason());
            assertEquals(1, outboxPublisher.getDeadLetterCount().get());
        }

        @Test
        @DisplayName("Backoff Calculation: Backoff delay respects bounds and jitter")
        void testBackoffJitterBounds() {
            long backoff1 = outboxPublisher.calculateBackoffSeconds(1); // 2 * 2^0 = 2 + jitter [0..2]
            assertTrue(backoff1 >= 2 && backoff1 <= 5);

            long backoff3 = outboxPublisher.calculateBackoffSeconds(3); // 2 * 2^2 = 8 + jitter [0..2]
            assertTrue(backoff3 >= 8 && backoff3 <= 11);

            long backoffHigh = outboxPublisher.calculateBackoffSeconds(20); // capped at 300 + jitter
            assertTrue(backoffHigh <= 303);
        }
    }

    @Nested
    @DisplayName("4. Consumer Idempotency & Deduplication Engine")
    class ConsumerDeduplicationTests {

        @Test
        @DisplayName("First Delivery: Consumer executes business logic and persists inbox record")
        void testConsumerIdempotentFirstExecution() {
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-cons-1", "InvoiceNotificationConsumer"))
                    .thenReturn(false);

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            AtomicInteger executionCounter = new AtomicInteger(0);

            boolean executed = deduplicationService.executeIfNew(
                    "evt-cons-1", "InvoiceNotificationConsumer", "tenant_alpha", executionCounter::incrementAndGet
            );

            assertTrue(executed);
            assertEquals(1, executionCounter.get());
            verify(consumerInboxRepository, times(1)).save(any(ConsumerInboxEntity.class));
        }

        @Test
        @DisplayName("Duplicate Delivery: Suppresses duplicate execution for redelivered event")
        void testConsumerIdempotentDuplicateSuppression() {
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-cons-dup", "InvoiceNotificationConsumer"))
                    .thenReturn(true); // Already processed

            AtomicInteger executionCounter = new AtomicInteger(0);

            boolean executed = deduplicationService.executeIfNew(
                    "evt-cons-dup", "InvoiceNotificationConsumer", "tenant_alpha", executionCounter::incrementAndGet
            );

            assertFalse(executed);
            assertEquals(0, executionCounter.get());
            verify(consumerInboxRepository, never()).save(any(ConsumerInboxEntity.class));
        }

        @Test
        @DisplayName("Race Condition: Database unique constraint conflict is handled safely")
        void testConcurrentConsumerDuplicateHandling() {
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-race", "BillingConsumer"))
                    .thenReturn(false);

            when(consumerInboxRepository.save(any(ConsumerInboxEntity.class)))
                    .thenThrow(new DataIntegrityViolationException("Unique constraint violation"));

            AtomicInteger counter = new AtomicInteger(0);
            boolean executed = deduplicationService.executeIfNew(
                    "evt-race", "BillingConsumer", "tenant_race", counter::incrementAndGet
            );

            assertFalse(executed);
        }
    }

    @Nested
    @DisplayName("5. Super Admin Operations & Observability")
    class SuperAdminOperationsTests {

        @Test
        @DisplayName("Metrics: Returns correct operational stats and oldest pending age")
        void testAdminMetricsCalculation() {
            when(outboxEventRepository.countByStatus(OutboxStatus.PENDING)).thenReturn(12L);
            when(outboxEventRepository.countByStatus(OutboxStatus.PROCESSING)).thenReturn(3L);
            when(outboxEventRepository.countByStatus(OutboxStatus.PROCESSED)).thenReturn(1500L);
            when(outboxEventRepository.countByStatus(OutboxStatus.FAILED)).thenReturn(2L);
            when(outboxEventRepository.countByStatus(OutboxStatus.DEAD_LETTER)).thenReturn(1L);

            OutboxEvent oldest = OutboxEvent.builder()
                    .createdAt(LocalDateTime.now().minusMinutes(5))
                    .build();
            when(outboxEventRepository.findFirstByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                    .thenReturn(Optional.of(oldest));

            ResponseEntity<ApiResponse<Map<String, Object>>> response = adminController.getOutboxMetrics();

            assertEquals(200, response.getStatusCode().value());
            assertNotNull(response.getBody());
            Map<String, Object> data = response.getBody().getData();
            assertEquals(12L, data.get("pendingCount"));
            assertEquals(3L, data.get("processingCount"));
            assertEquals(1500L, data.get("processedCount"));
            assertEquals(1L, data.get("deadLetterCount"));
            assertTrue(((Long) data.get("oldestPendingAgeSeconds")) >= 290L);
        }

        @Test
        @DisplayName("Event Query: Filters by tenantId and status with pagination")
        void testAdminEventSearchAndFiltering() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-search-1")
                    .tenantId("tenant_beta")
                    .status(OutboxStatus.DEAD_LETTER)
                    .eventType(EventType.REFUND_COMPLETED)
                    .build();

            Page<OutboxEvent> page = new PageImpl<>(List.of(event));

            when(outboxEventRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(
                    eq("tenant_beta"), eq(OutboxStatus.DEAD_LETTER), any(PageRequest.class)
            )).thenReturn(page);

            ResponseEntity<ApiResponse<Page<OutboxEvent>>> response = adminController.listEvents(
                    OutboxStatus.DEAD_LETTER, null, "tenant_beta", 0, 10
            );

            assertEquals(200, response.getStatusCode().value());
            assertEquals(1, response.getBody().getData().getContent().size());
            assertEquals("evt-search-1", response.getBody().getData().getContent().get(0).getEventId());
        }

        @Test
        @DisplayName("Manual Retry: Reschedules dead-letter event for immediate retry")
        void testAdminManualRetry() {
            OutboxEvent deadEvent = OutboxEvent.builder()
                    .eventId("evt-dead-retry")
                    .status(OutboxStatus.DEAD_LETTER)
                    .failureReason("Temporary gateway crash")
                    .build();

            when(outboxEventRepository.findByEventId("evt-dead-retry")).thenReturn(Optional.of(deadEvent));
            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ResponseEntity<ApiResponse<OutboxEvent>> response = adminController.retryEvent("evt-dead-retry", mockAuth);

            assertEquals(200, response.getStatusCode().value());
            OutboxEvent updated = response.getBody().getData();
            assertEquals(OutboxStatus.PENDING, updated.getStatus());
            assertNull(updated.getClaimToken());
            assertTrue(updated.getFailureReason().contains("Manual retry"));
        }

        @Test
        @DisplayName("Administrative Replay: Replays event preserving original stable identity")
        void testAdminAdministrativeReplay() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-replay-orig")
                    .status(OutboxStatus.PROCESSED)
                    .build();

            when(outboxEventRepository.findByEventId("evt-replay-orig")).thenReturn(Optional.of(event));
            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ResponseEntity<ApiResponse<OutboxEvent>> response = adminController.replayEvent("evt-replay-orig", mockAuth);

            assertEquals(200, response.getStatusCode().value());
            assertEquals("evt-replay-orig", response.getBody().getData().getEventId());
            assertEquals(OutboxStatus.PENDING, response.getBody().getData().getStatus());
            assertTrue(response.getBody().getData().getFailureReason().contains("Manual replay"));
        }
    }

    @Nested
    @DisplayName("6. Webhook Compatibility & Event Dispatching")
    class WebhookCompatibilityTests {

        @Test
        @DisplayName("Webhook Integration: Dispatches domain event to webhook delivery enqueuer")
        void testWebhookDeliveryEnqueuerInvoked() {
            OutboxEvent event = OutboxEvent.builder()
                    .id(10L)
                    .eventId("evt-wh-10")
                    .eventType(EventType.SUBSCRIPTION_ACTIVATED)
                    .aggregateType("Subscription")
                    .aggregateId(88L)
                    .userId(99L)
                    .tenantId("tenant_wh")
                    .payload("{\"plan\":\"enterprise\"}")
                    .status(OutboxStatus.PENDING)
                    .availableAt(LocalDateTime.now().minusSeconds(1))
                    .build();

            when(outboxEventRepository.findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(
                    eq(OutboxStatus.PENDING), any(LocalDateTime.class), any(PageRequest.class)
            )).thenReturn(List.of(event));

            when(outboxEventRepository.findByEventIdAndClaimToken(eq("evt-wh-10"), anyString()))
                    .thenReturn(Optional.of(event));

            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

            int processed = outboxPublisher.publishPendingEvents(10);

            assertEquals(1, processed);
            verify(applicationEventPublisher, times(1)).publishEvent(any(DomainEvent.class));
            verify(webhookDeliveryEnqueuer, times(1)).enqueue(any(DomainEvent.class));
            assertEquals(1, outboxPublisher.getPublishedSuccessCount().get());
        }
    }
}

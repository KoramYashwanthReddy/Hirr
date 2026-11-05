package com.hyrrapp.modules.billing.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.config.redis.LockService;
import com.hyrrapp.config.redis.RedisLockService;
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
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 13: Transactional Outbox, Event Delivery & Background Jobs Test Suite")
public class Module13TransactionalOutboxAndEventDeliveryTest {

    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private ConsumerInboxRepository consumerInboxRepository;
    @Mock private ApplicationEventPublisher applicationEventPublisher;
    @Mock private WebhookDeliveryEnqueuer webhookDeliveryEnqueuer;
    @Mock private BillingNotificationService notificationService;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private PaymentTransactionRepository transactionRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private LockService lockService;
    @Mock private Authentication mockAuth;

    private ObjectMapper objectMapper;
    private TransactionalOutboxService transactionalOutboxService;
    private BillingTransactionalOutboxService billingOutboxService;
    private ReliableOutboxEventPublisher outboxPublisher;
    private OutboxConsumerDeduplicationService deduplicationService;
    private BillingDomainEventConsumer billingEventConsumer;
    private BillingDistributedJobCoordinator jobCoordinator;
    private SuperAdminOutboxController adminOutboxController;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        transactionalOutboxService = new TransactionalOutboxService(outboxEventRepository, objectMapper);
        billingOutboxService = new BillingTransactionalOutboxService(transactionalOutboxService);

        outboxPublisher = new ReliableOutboxEventPublisher(
                outboxEventRepository, applicationEventPublisher, webhookDeliveryEnqueuer, objectMapper
        );

        deduplicationService = new OutboxConsumerDeduplicationService(consumerInboxRepository);
        billingEventConsumer = new BillingDomainEventConsumer(
                deduplicationService,
                notificationService,
                subscriptionRepository,
                transactionRepository,
                refundRepository,
                invoiceRepository
        );

        ObjectProvider<LockService> lockProvider = mock(ObjectProvider.class);
        when(lockProvider.getIfAvailable()).thenReturn(lockService);
        jobCoordinator = new BillingDistributedJobCoordinator(lockProvider);

        ObjectProvider<BillingDistributedJobCoordinator> coordinatorProvider = mock(ObjectProvider.class);
        when(coordinatorProvider.getIfAvailable()).thenReturn(jobCoordinator);

        adminOutboxController = new SuperAdminOutboxController(
                outboxEventRepository,
                outboxPublisher,
                coordinatorProvider
        );

        when(mockAuth.getName()).thenReturn("billing_admin");

        // Default repository save mocks
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // =========================================================================
    // 1. Transactional Outbox Atomic Persistence Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Transactional Outbox Atomic Persistence")
    class TransactionalOutboxPersistenceTests {

        @Test
        @DisplayName("1.1 Subscription activation emits atomic SUBSCRIPTION_ACTIVATED event with safe payload")
        void testSubscriptionActivationOutboxPersistence() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(1001L)
                    .billingAccountId(501L)
                    .userId(42L)
                    .companyId(10L)
                    .planId(2L)
                    .status(SubscriptionStatus.ACTIVE)
                    .currentPeriodStart(LocalDateTime.now())
                    .currentPeriodEnd(LocalDateTime.now().plusMonths(1))
                    .build();

            OutboxEvent event = billingOutboxService.publishSubscriptionActivated(sub, "test-actor");

            assertNotNull(event);
            assertEquals(EventType.SUBSCRIPTION_ACTIVATED, event.getEventType());
            assertEquals("Subscription", event.getAggregateType());
            assertEquals(1001L, event.getAggregateId());
            assertEquals("tenant_10", event.getTenantId());
            assertEquals(OutboxStatus.PENDING, event.getStatus());
            assertNotNull(event.getPayload());
            assertTrue(event.getPayload().contains("\"subscriptionId\":1001"));
            assertTrue(event.getPayload().contains("\"planId\":2"));
            verify(outboxEventRepository, times(1)).save(any(OutboxEvent.class));
        }

        @Test
        @DisplayName("1.2 Payment confirmation emits atomic PAYMENT_CONFIRMED event without sensitive secrets")
        void testPaymentConfirmationOutboxPersistence() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(2001L)
                    .transactionNo("TXN-2001")
                    .providerOrderId("order_rzp_123")
                    .providerPaymentId("pay_rzp_456")
                    .billingAccountId(501L)
                    .subscriptionId(1001L)
                    .customerId(42L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .amount(new BigDecimal("15.00"))
                    .currency("INR")
                    .customerEmail("user@example.com")
                    .verifiedAt(LocalDateTime.now())
                    .build();

            OutboxEvent event = billingOutboxService.publishPaymentConfirmed(tx, "verification-engine");

            assertNotNull(event);
            assertEquals(EventType.PAYMENT_CONFIRMED, event.getEventType());
            assertEquals("PaymentTransaction", event.getAggregateType());
            assertEquals(2001L, event.getAggregateId());
            assertEquals("user_42", event.getTenantId());
            assertNotNull(event.getPayload());
            assertTrue(event.getPayload().contains("TXN-2001"));
            assertTrue(event.getPayload().contains("15.00"));
            assertFalse(event.getPayload().contains("secret"));
        }

        @Test
        @DisplayName("1.3 Payment failure emits atomic PAYMENT_FAILED event")
        void testPaymentFailureOutboxPersistence() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(2002L)
                    .transactionNo("TXN-2002")
                    .providerOrderId("order_rzp_789")
                    .billingAccountId(501L)
                    .customerId(10L)
                    .customerType(PlanAudience.COMPANY)
                    .amount(new BigDecimal("5.00"))
                    .currency("INR")
                    .customerEmail("admin@company.com")
                    .build();

            OutboxEvent event = billingOutboxService.publishPaymentFailed(tx, "Card declined by bank", "razorpay");

            assertNotNull(event);
            assertEquals(EventType.PAYMENT_FAILED, event.getEventType());
            assertEquals("tenant_10", event.getTenantId());
            assertTrue(event.getPayload().contains("Card declined by bank"));
        }

        @Test
        @DisplayName("1.4 Plan change emits atomic SUBSCRIPTION_PLAN_CHANGED event")
        void testSubscriptionPlanChangeOutboxPersistence() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(1001L)
                    .billingAccountId(501L)
                    .userId(42L)
                    .planId(3L)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            OutboxEvent event = billingOutboxService.publishSubscriptionPlanChanged(
                    sub, 2L, 3L, "PREMIUM", "PRO", new BigDecimal("10.00"), "user@example.com"
            );

            assertNotNull(event);
            assertEquals(EventType.SUBSCRIPTION_PLAN_CHANGED, event.getEventType());
            assertTrue(event.getPayload().contains("\"oldPlanCode\":\"PREMIUM\""));
            assertTrue(event.getPayload().contains("\"newPlanCode\":\"PRO\""));
        }

        @Test
        @DisplayName("1.5 Refund completed emits atomic REFUND_COMPLETED event")
        void testRefundCompletedOutboxPersistence() {
            RefundEntity refund = RefundEntity.builder()
                    .id(3001L)
                    .refundNo("REF-3001")
                    .transactionId(2001L)
                    .billingAccountId(501L)
                    .customerId(42L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .amount(new BigDecimal("15.00"))
                    .currency("INR")
                    .providerRefundId("rfnd_rzp_999")
                    .status(RefundStatus.SUCCEEDED)
                    .build();

            OutboxEvent event = billingOutboxService.publishRefundCompleted(refund, "refund-admin");

            assertNotNull(event);
            assertEquals(EventType.REFUND_COMPLETED, event.getEventType());
            assertTrue(event.getPayload().contains("REF-3001"));
            assertTrue(event.getPayload().contains("rfnd_rzp_999"));
        }

        @Test
        @DisplayName("1.6 Invoice finalized emits atomic INVOICE_FINALIZED event")
        void testInvoiceFinalizedOutboxPersistence() {
            InvoiceEntity invoice = InvoiceEntity.builder()
                    .id(4001L)
                    .invoiceNumber("INV-2026-0001")
                    .billingAccountId(501L)
                    .userId(42L)
                    .totalAmount(new BigDecimal("15.00"))
                    .currency("INR")
                    .status(InvoiceStatus.PAID)
                    .dueDate(LocalDateTime.now().plusDays(30))
                    .build();

            OutboxEvent event = billingOutboxService.publishInvoiceFinalized(invoice, "invoice-engine");

            assertNotNull(event);
            assertEquals(EventType.INVOICE_FINALIZED, event.getEventType());
            assertTrue(event.getPayload().contains("INV-2026-0001"));
        }
    }

    // =========================================================================
    // 2. Background Outbox Relay & Lease Claiming Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Outbox Relay, Leases & Concurrency Protection")
    class OutboxRelayAndConcurrencyTests {

        @Test
        @DisplayName("2.1 Relay safely claims batch with lease token and expires claims on crash")
        void testRelayClaimingAndLeaseToken() {
            OutboxEvent pendingEvent = OutboxEvent.builder()
                    .id(1L)
                    .eventId("evt-relay-01")
                    .eventType(EventType.SUBSCRIPTION_ACTIVATED)
                    .aggregateType("Subscription")
                    .aggregateId(1001L)
                    .status(OutboxStatus.PENDING)
                    .attemptCount(0)
                    .availableAt(LocalDateTime.now().minusSeconds(10))
                    .payload("{\"subscriptionId\":1001}")
                    .build();

            when(outboxEventRepository.findPendingForClaimWithLock(eq(OutboxStatus.PENDING), any(LocalDateTime.class), any(PageRequest.class)))
                    .thenReturn(List.of(pendingEvent));

            var claimedBatch = outboxPublisher.claimPendingBatch(25);

            assertEquals(1, claimedBatch.size());
            assertEquals("evt-relay-01", claimedBatch.get(0).event().getEventId());
            assertEquals(OutboxStatus.PROCESSING, claimedBatch.get(0).event().getStatus());
            assertNotNull(claimedBatch.get(0).claimToken());
            assertNotNull(claimedBatch.get(0).event().getClaimUntil());
            assertEquals(1, claimedBatch.get(0).event().getAttemptCount());
        }

        @Test
        @DisplayName("2.2 Expired worker claim is recovered and rescheduled for retry")
        void testExpiredLeaseRecovery() {
            OutboxEvent stalledEvent = OutboxEvent.builder()
                    .id(2L)
                    .eventId("evt-stalled-01")
                    .eventType(EventType.PAYMENT_CONFIRMED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("stale-worker-token")
                    .claimUntil(LocalDateTime.now().minusMinutes(5))
                    .attemptCount(1)
                    .build();

            when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any(LocalDateTime.class)))
                    .thenReturn(List.of(stalledEvent));

            int recovered = outboxPublisher.recoverExpiredClaims();

            assertEquals(1, recovered);
            assertNull(stalledEvent.getClaimToken());
            assertNull(stalledEvent.getClaimUntil());
            assertEquals(OutboxStatus.PENDING, stalledEvent.getStatus());
            verify(outboxEventRepository).save(stalledEvent);
        }

        @Test
        @DisplayName("2.3 Outdated worker cannot record outcome if claim lease expired or stolen")
        void testStaleWorkerClaimRejected() {
            when(outboxEventRepository.findByEventIdAndClaimToken("evt-stale", "expired-token"))
                    .thenReturn(Optional.empty());

            outboxPublisher.recordPublicationOutcome("evt-stale", "expired-token", true, null);

            verify(outboxEventRepository, never()).save(any(OutboxEvent.class));
        }
    }

    // =========================================================================
    // 3. Retries, Exponential Backoff & Dead-Letter Handling
    // =========================================================================
    @Nested
    @DisplayName("3. Retries, Backoff & Dead-Letter Queue")
    class RetryAndDeadLetterTests {

        @Test
        @DisplayName("3.1 Transient publication failure reschedules with exponential delay")
        void testTransientFailureExponentialBackoff() {
            OutboxEvent event = OutboxEvent.builder()
                    .id(3L)
                    .eventId("evt-retry-01")
                    .eventType(EventType.SUBSCRIPTION_RENEWED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("active-token")
                    .attemptCount(2)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-retry-01", "active-token"))
                    .thenReturn(Optional.of(event));

            outboxPublisher.recordPublicationOutcome("evt-retry-01", "active-token", false, "Connection timed out", true);

            assertEquals(OutboxStatus.PENDING, event.getStatus());
            assertNull(event.getClaimToken());
            assertNotNull(event.getFailureReason());
            assertTrue(event.getAvailableAt().isAfter(LocalDateTime.now()));
            verify(outboxEventRepository).save(event);
        }

        @Test
        @DisplayName("3.2 Max retry attempts exhaustion routes event to DEAD_LETTER")
        void testMaxRetriesDeadLetterRouting() {
            OutboxEvent event = OutboxEvent.builder()
                    .id(4L)
                    .eventId("evt-exhausted-01")
                    .eventType(EventType.INVOICE_FINALIZED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("active-token")
                    .attemptCount(5) // Default max attempts is 5
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-exhausted-01", "active-token"))
                    .thenReturn(Optional.of(event));

            outboxPublisher.recordPublicationOutcome("evt-exhausted-01", "active-token", false, "Service permanently unavailable", true);

            assertEquals(OutboxStatus.DEAD_LETTER, event.getStatus());
            assertNull(event.getClaimToken());
            assertTrue(event.getFailureReason().contains("Service permanently unavailable"));
            verify(outboxEventRepository).save(event);
        }

        @Test
        @DisplayName("3.3 Non-transient failure routes directly to DEAD_LETTER without endless retries")
        void testNonTransientFailureDirectDeadLetter() {
            OutboxEvent event = OutboxEvent.builder()
                    .id(5L)
                    .eventId("evt-poison-01")
                    .eventType(EventType.PAYMENT_CONFIRMED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("active-token")
                    .attemptCount(1)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-poison-01", "active-token"))
                    .thenReturn(Optional.of(event));

            outboxPublisher.recordPublicationOutcome("evt-poison-01", "active-token", false, "Corrupted JSON payload", false);

            assertEquals(OutboxStatus.DEAD_LETTER, event.getStatus());
        }
    }

    // =========================================================================
    // 4. Consumer Idempotency & Duplicate Suppression
    // =========================================================================
    @Nested
    @DisplayName("4. Consumer Idempotency & Inbox Deduplication")
    class ConsumerIdempotencyTests {

        @Test
        @DisplayName("4.1 First delivery of payment event creates notification and records inbox entry")
        void testFirstDeliveryProcessedSuccessfully() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(2001L)
                    .transactionNo("TXN-2001")
                    .amount(new BigDecimal("15.00"))
                    .currency("INR")
                    .customerEmail("user@example.com")
                    .build();

            when(transactionRepository.findById(2001L)).thenReturn(Optional.of(tx));
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-pay-01", "BillingDomainEventConsumer"))
                    .thenReturn(false);

            DomainEvent domainEvent = DomainEvent.builder()
                    .eventId("evt-pay-01")
                    .eventType(EventType.PAYMENT_CONFIRMED)
                    .aggregateType("PaymentTransaction")
                    .aggregateId(2001L)
                    .tenantId("user_42")
                    .payload(Map.of("transactionId", 2001L, "amount", "15.00"))
                    .build();

            billingEventConsumer.handleBillingDomainEvent(domainEvent);

            verify(notificationService, times(1)).sendPaymentConfirmationNotification(eq(tx), isNull());
            verify(consumerInboxRepository, times(1)).save(any(ConsumerInboxEntity.class));
        }

        @Test
        @DisplayName("4.2 Duplicate delivery of same eventId is suppressed by consumer inbox")
        void testDuplicateDeliverySuppressed() {
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-dup-01", "BillingDomainEventConsumer"))
                    .thenReturn(true);

            DomainEvent domainEvent = DomainEvent.builder()
                    .eventId("evt-dup-01")
                    .eventType(EventType.PAYMENT_CONFIRMED)
                    .aggregateType("PaymentTransaction")
                    .aggregateId(2001L)
                    .tenantId("user_42")
                    .payload(Map.of("transactionId", 2001L))
                    .build();

            billingEventConsumer.handleBillingDomainEvent(domainEvent);

            verify(notificationService, never()).sendPaymentConfirmationNotification(any(), any());
            verify(transactionRepository, never()).findById(anyLong());
        }

        @Test
        @DisplayName("4.3 Notification failure is safely caught and does not re-throw")
        void testNotificationFailureSafelyIsolated() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(2001L)
                    .transactionNo("TXN-2001")
                    .build();

            when(transactionRepository.findById(2001L)).thenReturn(Optional.of(tx));
            when(consumerInboxRepository.existsByEventIdAndConsumerName("evt-err-01", "BillingDomainEventConsumer"))
                    .thenReturn(false);
            doThrow(new RuntimeException("Mail server down"))
                    .when(notificationService).sendPaymentConfirmationNotification(any(), any());

            DomainEvent domainEvent = DomainEvent.builder()
                    .eventId("evt-err-01")
                    .eventType(EventType.PAYMENT_CONFIRMED)
                    .aggregateType("PaymentTransaction")
                    .aggregateId(2001L)
                    .build();

            assertDoesNotThrow(() -> billingEventConsumer.handleBillingDomainEvent(domainEvent));
        }
    }

    // =========================================================================
    // 5. Distributed Background Job Coordination Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Distributed Background Job Coordination")
    class DistributedJobCoordinationTests {

        @Test
        @DisplayName("5.1 Job coordinator executes task under distributed lock and records metrics")
        void testJobExecutionUnderLock() {
            RedisLockService.LockHandle mockHandle = mock(RedisLockService.LockHandle.class);
            when(lockService.acquireLock(eq("billing_job"), eq("test-renewal-job"), eq(300L)))
                    .thenReturn(mockHandle);

            AtomicBoolean executed = new AtomicBoolean(false);
            boolean result = jobCoordinator.executeWithLock("test-renewal-job", 300, () -> executed.set(true));

            assertTrue(result);
            assertTrue(executed.get());
            verify(mockHandle, times(1)).close();

            var stats = jobCoordinator.getJobExecutionStats();
            assertTrue(stats.containsKey("test-renewal-job"));
            assertEquals(1L, stats.get("test-renewal-job").get("totalRuns"));
            assertEquals(1L, stats.get("test-renewal-job").get("successRuns"));
            assertEquals(0L, stats.get("test-renewal-job").get("failedRuns"));
        }

        @Test
        @DisplayName("5.2 When distributed lock is held by another instance, job execution is skipped")
        void testJobExecutionSkippedWhenLocked() {
            when(lockService.acquireLock(eq("billing_job"), eq("locked-job"), eq(60L)))
                    .thenReturn(null);

            AtomicBoolean executed = new AtomicBoolean(false);
            boolean result = jobCoordinator.executeWithLock("locked-job", 60, () -> executed.set(true));

            assertFalse(result);
            assertFalse(executed.get());
        }
    }

    // =========================================================================
    // 6. Super Admin Operations & Recovery Tests
    // =========================================================================
    @Nested
    @DisplayName("6. Super Admin Operations & Event Recovery")
    class SuperAdminOutboxOperationsTests {

        @Test
        @DisplayName("6.1 Super admin can retrieve outbox metrics and telemetry")
        void testGetOutboxMetrics() {
            when(outboxEventRepository.countByStatus(OutboxStatus.PENDING)).thenReturn(5L);
            when(outboxEventRepository.countByStatus(OutboxStatus.PROCESSING)).thenReturn(2L);
            when(outboxEventRepository.countByStatus(OutboxStatus.PROCESSED)).thenReturn(100L);
            when(outboxEventRepository.countByStatus(OutboxStatus.FAILED)).thenReturn(1L);
            when(outboxEventRepository.countByStatus(OutboxStatus.DEAD_LETTER)).thenReturn(3L);

            ResponseEntity<ApiResponse<Map<String, Object>>> response = adminOutboxController.getOutboxMetrics();

            assertEquals(200, response.getStatusCode().value());
            assertNotNull(response.getBody());
            Map<String, Object> data = response.getBody().getData();
            assertEquals(5L, data.get("pendingCount"));
            assertEquals(2L, data.get("processingCount"));
            assertEquals(100L, data.get("processedCount"));
            assertEquals(3L, data.get("deadLetterCount"));
        }

        @Test
        @DisplayName("6.2 Authorized admin can reschedule retry for dead-letter event")
        void testRetryDeadLetterEvent() {
            OutboxEvent deadEvent = OutboxEvent.builder()
                    .id(10L)
                    .eventId("evt-dead-01")
                    .status(OutboxStatus.DEAD_LETTER)
                    .failureReason("Max retries exceeded")
                    .build();

            when(outboxEventRepository.findByEventId("evt-dead-01")).thenReturn(Optional.of(deadEvent));

            ResponseEntity<ApiResponse<OutboxEvent>> response =
                    adminOutboxController.retryEvent("evt-dead-01", mockAuth);

            assertEquals(200, response.getStatusCode().value());
            assertEquals(OutboxStatus.PENDING, deadEvent.getStatus());
            assertNull(deadEvent.getClaimToken());
            assertTrue(deadEvent.getFailureReason().contains("Manual retry scheduled by billing_admin"));
            verify(outboxEventRepository).save(deadEvent);
        }

        @Test
        @DisplayName("6.3 Admin can trigger stale lease recovery manually")
        void testManualStaleLeaseRecovery() {
            when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            ResponseEntity<ApiResponse<Map<String, Object>>> response = adminOutboxController.recoverStaleLeases();

            assertEquals(200, response.getStatusCode().value());
            assertEquals(0, response.getBody().getData().get("recoveredLeases"));
        }

        @Test
        @DisplayName("6.4 Admin can view background job telemetry")
        void testGetBackgroundJobTelemetry() {
            ResponseEntity<ApiResponse<Map<String, Object>>> response = adminOutboxController.getJobExecutionStats();

            assertEquals(200, response.getStatusCode().value());
            assertNotNull(response.getBody().getData());
        }
    }
}

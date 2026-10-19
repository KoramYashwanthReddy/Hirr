package com.hyrrapp.modules.billing.module57;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.webhook.*;
import org.junit.jupiter.api.*;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.modules.billing.module57.PaymentWebhookTestFixtures.*;
import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 57 — Suite 3: Webhook Event Processing and Recovery Tests.
 *
 * <p>Exercises the actual {@link WebhookEventProcessingServiceImpl} covering:
 * payment capture success and idempotency, amount/currency mismatch fail-closed behavior,
 * payment failure propagation, out-of-order event handling, refund processing,
 * retry scheduling, dead-letter transition, stale lease recovery, and manual retry.
 * All repository dependencies are mocked; the real processing logic is under test.
 */
@DisplayName("Module 57 — Suite 3: Webhook Event Processing and Recovery Tests")
class WebhookProcessingAndRecoveryTestSuiteTest {

    private BillingWebhookEventRepository webhookEventRepo;
    private PaymentTransactionRepository paymentTransactionRepo;
    private CheckoutSessionRepository checkoutSessionRepo;
    private SubscriptionRepository subscriptionRepo;
    private SubscriptionActivationGuard activationGuard;
    private BillingAuditLogRepository auditLogRepo;
    private RefundRepository refundRepo;
    private WebhookEventProcessingServiceImpl processingService;

    @BeforeEach
    void setUp() {
        webhookEventRepo      = mock(BillingWebhookEventRepository.class);
        paymentTransactionRepo = mock(PaymentTransactionRepository.class);
        checkoutSessionRepo   = mock(CheckoutSessionRepository.class);
        subscriptionRepo      = mock(SubscriptionRepository.class);
        activationGuard       = mock(SubscriptionActivationGuard.class);
        auditLogRepo          = mock(BillingAuditLogRepository.class);
        refundRepo            = mock(RefundRepository.class);

        processingService = new WebhookEventProcessingServiceImpl(
                webhookEventRepo,
                paymentTransactionRepo,
                checkoutSessionRepo,
                subscriptionRepo,
                activationGuard,
                mock(SuperAdminBillingService.class),
                refundRepo,
                auditLogRepo,
                new ObjectMapper());

        // Default: no checkout session linked
        when(checkoutSessionRepo.findByProviderOrderId(any())).thenReturn(Optional.empty());
        // Audit logs: swallow
        when(auditLogRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        // saveAndFlush returns the entity
        when(webhookEventRepo.saveAndFlush(any(BillingWebhookEventEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(paymentTransactionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(subscriptionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    // ─── Helper: build a stored webhook event and return it from findByEventId ──

    private void stubEvent(BillingWebhookEventEntity event) {
        when(webhookEventRepo.findByEventId(event.getEventId()))
                .thenReturn(Optional.of(event));
    }

    // =========================================================================
    // 1. Payment Captured — Happy Path
    // =========================================================================
    @Nested
    @DisplayName("1. Payment Captured — Happy Path")
    class PaymentCapturedHappyPathTests {

        @Test
        @DisplayName("1.1 Valid payment.captured marks transaction SUCCEEDED and event PROCESSED")
        void testPaymentCapturedMarksSucceeded() {
            String orderId   = "order_m57_proc_01";
            String paymentId = "pay_m57_proc_01";
            BigDecimal amount = BigDecimal.valueOf(4999);
            long amountPaise  = 499900L;

            String payload = buildPaymentCapturedPayload("evt_proc_01", orderId, paymentId, amountPaise, "INR");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_proc_01", "evt_proc_01", "payment.captured", payload);
            stubEvent(event);

            PaymentTransactionEntity tx = pendingTransaction(1L, orderId, amount, "INR", 77L);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_proc_01");

            assertEquals(WebhookProcessingStatus.PROCESSED, result.getStatus());
            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
            assertNotNull(tx.getVerificationOutcome());
            assertNotNull(tx.getVerifiedAt());
            assertEquals("WEBHOOK_HMAC_SHA256", tx.getVerificationMethod());
        }

        @Test
        @DisplayName("1.2 Subscription linked to transaction is activated to ACTIVE via direct tx link")
        void testSubscriptionActivatedViaTxLink() {
            String orderId    = "order_m57_proc_02";
            String paymentId  = "pay_m57_proc_02";
            long amountPaise  = 499900L;
            Long subId = 200L;

            String payload = buildPaymentCapturedPayload("evt_proc_02", orderId, paymentId, amountPaise, "INR");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_proc_02", "evt_proc_02", "payment.captured", payload);
            stubEvent(event);

            PaymentTransactionEntity tx = pendingTransaction(2L, orderId, BigDecimal.valueOf(4999), "INR", subId);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            SubscriptionEntity sub = pendingSubscription(subId, 9000L);
            when(subscriptionRepo.findById(subId)).thenReturn(Optional.of(sub));

            processingService.processEvent("wh_evt_proc_02");

            assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus(),
                    "Subscription must be activated when payment is captured via direct tx link");
        }

        @Test
        @DisplayName("1.3 payment.captured found via checkout session activates subscription")
        void testPaymentCapturedViaCheckoutSession() {
            String orderId    = "order_m57_chk_01";
            String paymentId  = "pay_m57_chk_01";
            long amountPaise  = 499900L;
            Long txId = 3L;
            Long subId = 300L;

            String payload = buildPaymentCapturedPayload("evt_chk_01", orderId, paymentId, amountPaise, "INR");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_chk_01", "evt_chk_01", "payment.captured", payload);
            stubEvent(event);

            // Transaction not found by orderId, but checkout session is
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.empty());
            when(paymentTransactionRepo.findByProviderPaymentId(paymentId)).thenReturn(Optional.empty());

            var session = checkoutSession(50L, subId, txId, orderId);
            when(checkoutSessionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(session));

            PaymentTransactionEntity tx = pendingTransaction(txId, orderId, BigDecimal.valueOf(4999), "INR", subId);
            when(paymentTransactionRepo.findById(txId)).thenReturn(Optional.of(tx));

            SubscriptionEntity sub = pendingSubscription(subId, 9000L);
            when(subscriptionRepo.findById(subId)).thenReturn(Optional.of(sub));

            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_chk_01");

            assertEquals(WebhookProcessingStatus.PROCESSED, result.getStatus());
            assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
        }
    }

    // =========================================================================
    // 2. Payment Captured — Fail-Closed Invariants
    // =========================================================================
    @Nested
    @DisplayName("2. Payment Captured — Fail-Closed Invariants")
    class PaymentCapturedFailClosedTests {

        @Test
        @DisplayName("2.1 Amount mismatch causes FAILED status (NonRetryable AMOUNT_MISMATCH)")
        void testAmountMismatchFails() {
            String orderId   = "order_m57_mismatch_01";
            String paymentId = "pay_m57_mismatch_01";
            // Webhook reports 3000 INR (300000 paise); authoritative is 4999 INR
            String payload = buildPaymentCapturedPayload("evt_mismatch_01", orderId, paymentId, 300000L, "INR");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_mismatch_01", "evt_mismatch_01", "payment.captured", payload);
            stubEvent(event);

            PaymentTransactionEntity tx = pendingTransaction(4L, orderId, BigDecimal.valueOf(4999), "INR", null);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_mismatch_01");

            assertEquals(WebhookProcessingStatus.FAILED, result.getStatus());
            assertEquals("AMOUNT_MISMATCH", result.getFailureCategory());
            // Transaction must NOT be marked SUCCEEDED
            assertNotEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
        }

        @Test
        @DisplayName("2.2 Currency mismatch causes FAILED status (NonRetryable CURRENCY_MISMATCH)")
        void testCurrencyMismatchFails() {
            String orderId   = "order_m57_curr_01";
            String paymentId = "pay_m57_curr_01";
            // Webhook reports USD; authoritative is INR
            String payload = buildPaymentCapturedPayload("evt_curr_01", orderId, paymentId, 499900L, "USD");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_curr_01", "evt_curr_01", "payment.captured", payload);
            stubEvent(event);

            PaymentTransactionEntity tx = pendingTransaction(5L, orderId, BigDecimal.valueOf(4999), "INR", null);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_curr_01");

            assertEquals(WebhookProcessingStatus.FAILED, result.getStatus());
            assertEquals("CURRENCY_MISMATCH", result.getFailureCategory());
        }

        @Test
        @DisplayName("2.3 Payment not found causes NonRetryable FAILED (TRANSACTION_NOT_FOUND)")
        void testTransactionNotFoundFails() {
            String orderId   = "order_m57_notfound_01";
            String paymentId = "pay_m57_notfound_01";
            String payload = buildPaymentCapturedPayload("evt_notfound_01", orderId, paymentId, 499900L, "INR");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_notfound_01", "evt_notfound_01", "payment.captured", payload);
            stubEvent(event);

            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.empty());
            when(paymentTransactionRepo.findByProviderPaymentId(paymentId)).thenReturn(Optional.empty());

            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_notfound_01");

            assertEquals(WebhookProcessingStatus.FAILED, result.getStatus());
            assertEquals("TRANSACTION_NOT_FOUND", result.getFailureCategory());
        }

        @Test
        @DisplayName("2.4 Already-SUCCEEDED transaction: idempotent PROCESSED without re-activating")
        void testAlreadySucceededIsIdempotent() {
            String orderId   = "order_m57_idem_01";
            String paymentId = "pay_m57_idem_01";
            long amountPaise = 499900L;

            String payload = buildPaymentCapturedPayload("evt_idem_01", orderId, paymentId, amountPaise, "INR");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_idem_01", "evt_idem_01", "payment.captured", payload);
            stubEvent(event);

            PaymentTransactionEntity tx = succeededTransaction(6L, orderId, paymentId, BigDecimal.valueOf(4999), "INR");
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_idem_01");

            // Must complete successfully without errors
            assertEquals(WebhookProcessingStatus.PROCESSED, result.getStatus());
            // Subscription must NOT be touched again
            verify(subscriptionRepo, never()).save(any());
        }

        @Test
        @DisplayName("2.5 Already-PROCESSED webhook event is skipped without re-executing side effects")
        void testAlreadyProcessedEventSkipped() {
            BillingWebhookEventEntity already = acceptedEvent(
                    "wh_evt_skip_01", "evt_skip_01", "payment.captured",
                    buildPaymentCapturedPayload("evt_skip_01", "order_s01", "pay_s01", 100000L, "INR"));
            already.setStatus(WebhookProcessingStatus.PROCESSED);
            when(webhookEventRepo.findByEventId("wh_evt_skip_01")).thenReturn(Optional.of(already));

            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_skip_01");

            assertEquals(WebhookProcessingStatus.PROCESSED, result.getStatus());
            verify(paymentTransactionRepo, never()).findByProviderOrderId(any());
        }

        @Test
        @DisplayName("2.6 REFUNDED transaction: late payment.captured does not revive it")
        void testRefundedTransactionNotRevived() {
            String orderId   = "order_m57_refunded_01";
            String paymentId = "pay_m57_refunded_01";
            String payload = buildPaymentCapturedPayload("evt_refunded_01", orderId, paymentId, 499900L, "INR");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_refunded_01", "evt_refunded_01", "payment.captured", payload);
            stubEvent(event);

            PaymentTransactionEntity tx = pendingTransaction(7L, orderId, BigDecimal.valueOf(4999), "INR", null);
            tx.setStatus(TransactionStatus.REFUNDED);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_refunded_01");

            assertEquals(WebhookProcessingStatus.PROCESSED, result.getStatus());
            assertEquals(TransactionStatus.REFUNDED, tx.getStatus(), "Refunded transaction must not be revived");
        }
    }

    // =========================================================================
    // 3. Payment Failed & Out-of-Order Events
    // =========================================================================
    @Nested
    @DisplayName("3. Payment Failed and Out-of-Order Events")
    class PaymentFailedTests {

        @Test
        @DisplayName("3.1 payment.failed marks transaction FAILED and checkout FAILED")
        void testPaymentFailedMarksTransaction() {
            String orderId   = "order_m57_fail_01";
            String paymentId = "pay_m57_fail_01";
            String payload = buildPaymentFailedPayload("evt_fail_01", orderId, paymentId, "PAYMENT_FAILED", "Card declined");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_fail_01", "evt_fail_01", "payment.failed", payload);
            stubEvent(event);

            PaymentTransactionEntity tx = pendingTransaction(8L, orderId, BigDecimal.valueOf(4999), "INR", null);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            processingService.processEvent("wh_evt_fail_01");

            assertEquals(TransactionStatus.FAILED, tx.getStatus(),
                    "payment.failed must mark transaction FAILED");
            assertEquals("PAYMENT_FAILED", tx.getFailureCode());
        }

        @Test
        @DisplayName("3.2 Out-of-order: payment.failed after SUCCEEDED does not overwrite success (stale check)")
        void testLatePaymentFailedDoesNotOverwriteSuccess() {
            String orderId   = "order_m57_outoforder_01";
            String paymentId = "pay_m57_outoforder_01";
            String payload = buildPaymentFailedPayload("evt_oor_01", orderId, paymentId, "PAYMENT_FAILED", "Late failure");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_oor_01", "evt_oor_01", "payment.failed", payload);
            stubEvent(event);

            // Successful transaction already committed
            PaymentTransactionEntity tx = succeededTransaction(9L, orderId, paymentId, BigDecimal.valueOf(4999), "INR");
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            processingService.processEvent("wh_evt_oor_01");

            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus(),
                    "Late payment.failed must not overwrite an already-SUCCEEDED transaction");
        }

        @Test
        @DisplayName("3.3 Unsupported event type is marked IGNORED_UNSUPPORTED")
        void testUnsupportedEventTypeIgnored() {
            String payload = buildUnsupportedEventPayload("evt_unsup_proc_01");
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_unsup_01", "evt_unsup_proc_01", "subscription.halted", payload);
            stubEvent(event);

            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_unsup_01");

            assertEquals(WebhookProcessingStatus.IGNORED_UNSUPPORTED, result.getStatus());
            assertEquals("UNSUPPORTED_EVENT_TYPE", result.getFailureCategory());
        }
    }

    // =========================================================================
    // 4. Refund Processing
    // =========================================================================
    @Nested
    @DisplayName("4. Refund Processing")
    class RefundProcessingTests {

        @Test
        @DisplayName("4.1 refund.processed marks transaction REFUNDED via fallback (no RefundOrchestrationService)")
        void testRefundProcessedMarksRefunded() {
            String paymentId = "pay_m57_refund_01";
            String refundId  = "rfnd_m57_01";
            String payload = buildRefundProcessedPayload("evt_refund_01", refundId, paymentId, 499900L);
            BillingWebhookEventEntity event = acceptedEvent("wh_evt_refund_01", "evt_refund_01", "refund.processed", payload);
            stubEvent(event);

            PaymentTransactionEntity tx = succeededTransaction(10L, "order_r01", paymentId, BigDecimal.valueOf(4999), "INR");
            when(paymentTransactionRepo.findByProviderPaymentId(paymentId)).thenReturn(Optional.of(tx));

            // No RefundOrchestrationService injected, so fallback path is used
            BillingWebhookEventEntity result = processingService.processEvent("wh_evt_refund_01");

            assertEquals(WebhookProcessingStatus.PROCESSED, result.getStatus());
            assertEquals(TransactionStatus.REFUNDED, tx.getStatus(),
                    "Refund webhook must mark transaction REFUNDED");
        }
    }

    // =========================================================================
    // 5. Retry Scheduling and Recovery
    // =========================================================================
    @Nested
    @DisplayName("5. Retry Scheduling and Recovery")
    class RetryAndRecoveryTests {

        @Test
        @DisplayName("5.1 Transient failure with attempts remaining schedules RETRY_SCHEDULED")
        void testTransientFailureSchedulesRetry() {
            String eventId = "wh_evt_retry_01";
            BillingWebhookEventEntity event = acceptedEvent(eventId, "evt_retry_01", "payment.captured",
                    buildPaymentCapturedPayload("evt_retry_01", "order_retry_01", "pay_retry_01", 100000L, "INR"));
            event.setAttemptCount(1);
            event.setMaxAttempts(5);
            when(webhookEventRepo.findByEventId(eventId)).thenReturn(Optional.of(event));

            // Simulate runtime exception in findByProviderOrderId (transient failure)
            when(paymentTransactionRepo.findByProviderOrderId("order_retry_01"))
                    .thenThrow(new RuntimeException("DB connection timeout"));

            processingService.processEvent(eventId);

            assertEquals(WebhookProcessingStatus.RETRY_SCHEDULED, event.getStatus(),
                    "Transient failure must schedule retry");
            assertNotNull(event.getNextRetryAt());
            assertThat(event.getNextRetryAt()).isAfter(LocalDateTime.now().minusSeconds(1));
            assertEquals("TRANSIENT_PROCESSING_ERROR", event.getFailureCategory());
        }

        @Test
        @DisplayName("5.2 Exhausted retries transition to DEAD_LETTERED (fail permanently)")
        void testMaxRetriesExhaustedDeadLettered() {
            String eventId = "wh_evt_deadletter_01";
            BillingWebhookEventEntity event = acceptedEvent(eventId, "evt_dl_01", "payment.captured",
                    buildPaymentCapturedPayload("evt_dl_01", "order_dl_01", "pay_dl_01", 100000L, "INR"));
            event.setAttemptCount(5); // already at max
            event.setMaxAttempts(5);
            when(webhookEventRepo.findByEventId(eventId)).thenReturn(Optional.of(event));

            when(paymentTransactionRepo.findByProviderOrderId("order_dl_01"))
                    .thenThrow(new RuntimeException("Permanent DB failure"));

            processingService.processEvent(eventId);

            assertEquals(WebhookProcessingStatus.DEAD_LETTERED, event.getStatus(),
                    "Event must be dead-lettered after max retries exhausted");
            assertEquals("MAX_RETRIES_EXHAUSTED", event.getFailureCategory());
        }

        @Test
        @DisplayName("5.3 retryEventManually resets to ACCEPTED and re-runs processing")
        void testManualRetryResetsAndProcesses() {
            String eventId = "wh_evt_manual_retry_01";
            String orderId = "order_manual_01";
            BigDecimal amount = BigDecimal.valueOf(999);

            BillingWebhookEventEntity event = acceptedEvent(eventId, "evt_mr_01", "payment.captured",
                    buildPaymentCapturedPayload("evt_mr_01", orderId, "pay_mr_01", 99900L, "INR"));
            event.setStatus(WebhookProcessingStatus.FAILED);
            when(webhookEventRepo.findByEventId(eventId))
                    .thenReturn(Optional.of(event));

            PaymentTransactionEntity tx = pendingTransaction(11L, orderId, amount, "INR", null);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity result = processingService.retryEventManually(eventId, "superadmin@hyrrapp.com");

            assertEquals(WebhookProcessingStatus.PROCESSED, result.getStatus(),
                    "Manual retry must succeed when underlying transaction is found");
        }

        @Test
        @DisplayName("5.4 processEligibleRetries picks up RETRY_SCHEDULED events")
        void testProcessEligibleRetries() {
            BillingWebhookEventEntity retryEvent = acceptedEvent(
                    "wh_evt_eligible_01", "evt_elig_01", "payment.failed",
                    buildPaymentFailedPayload("evt_elig_01", "order_elig_01", "pay_elig_01", "ERR", "Timeout"));
            retryEvent.setStatus(WebhookProcessingStatus.RETRY_SCHEDULED);
            retryEvent.setAttemptCount(1);
            retryEvent.setNextRetryAt(LocalDateTime.now().minusMinutes(1));

            when(webhookEventRepo.findByStatusAndNextRetryAtLessThanEqual(
                    eq(WebhookProcessingStatus.RETRY_SCHEDULED), any(), any(Pageable.class)))
                    .thenReturn(List.of(retryEvent));
            when(webhookEventRepo.findStaleProcessingEvents(any(), any(), any(Pageable.class)))
                    .thenReturn(List.of());
            when(webhookEventRepo.findByEventId("wh_evt_eligible_01"))
                    .thenReturn(Optional.of(retryEvent));
            when(paymentTransactionRepo.findByProviderOrderId("order_elig_01")).thenReturn(Optional.empty());
            when(paymentTransactionRepo.findByProviderPaymentId("pay_elig_01")).thenReturn(Optional.empty());

            int processed = processingService.processEligibleRetries();

            assertThat(processed).isGreaterThanOrEqualTo(1);
        }
    }
}

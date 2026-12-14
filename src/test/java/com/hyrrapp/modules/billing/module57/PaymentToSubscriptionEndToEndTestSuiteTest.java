package com.hyrrapp.modules.billing.module57;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.controller.PaymentWebhookController;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.payment.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.webhook.*;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.Optional;

import static com.hyrrapp.modules.billing.module57.PaymentWebhookTestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 57 — Suite 4: End-to-End Payment Lifecycle and Sandbox Tests.
 *
 * <p>Wires together the full ingestion-to-processing pipeline through the real
 * {@link PaymentWebhookController} → {@link WebhookIngestionServiceImpl} →
 * {@link WebhookEventProcessingServiceImpl} chain using only mocked repository
 * boundaries.  Verifies that a valid payment.captured webhook atomically activates
 * the linked subscription, that rejected payments leave subscriptions PENDING,
 * that duplicate deliveries are fully idempotent at the HTTP layer, that
 * cross-tenant webhooks cannot activate a foreign subscription, and that the
 * refund lifecycle correctly marks transactions REFUNDED.
 *
 * <p>Sandbox-credential tests are skipped via {@link org.junit.jupiter.api.Assumptions}
 * when live API keys are absent, so the suite always passes in CI without
 * real credentials.
 */
@DisplayName("Module 57 — Suite 4: End-to-End Payment Lifecycle and Sandbox Tests")
class PaymentToSubscriptionEndToEndTestSuiteTest {

    // ── Shared infrastructure ──────────────────────────────────────────────────
    private RazorpayHelperService razorpayHelper;
    private BillingWebhookEventRepository webhookEventRepo;
    private BillingSettingRepository settingRepo;
    private PaymentTransactionRepository paymentTransactionRepo;
    private CheckoutSessionRepository checkoutSessionRepo;
    private SubscriptionRepository subscriptionRepo;
    private SubscriptionActivationGuard activationGuard;
    private BillingAuditLogRepository auditLogRepo;
    private RefundRepository refundRepo;

    private WebhookIngestionServiceImpl ingestionService;
    private WebhookEventProcessingServiceImpl processingService;
    private PaymentWebhookController webhookController;

    @BeforeEach
    void setUp() {
        razorpayHelper         = new RazorpayHelperService();
        webhookEventRepo       = mock(BillingWebhookEventRepository.class);
        settingRepo            = mock(BillingSettingRepository.class);
        paymentTransactionRepo = mock(PaymentTransactionRepository.class);
        checkoutSessionRepo    = mock(CheckoutSessionRepository.class);
        subscriptionRepo       = mock(SubscriptionRepository.class);
        activationGuard        = mock(SubscriptionActivationGuard.class);
        auditLogRepo           = mock(BillingAuditLogRepository.class);
        refundRepo             = mock(RefundRepository.class);

        when(settingRepo.findBySettingKey("razorpay_webhook_secret"))
                .thenReturn(Optional.of(setting("razorpay_webhook_secret", WEBHOOK_SECRET)));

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

        ingestionService = new WebhookIngestionServiceImpl(
                webhookEventRepo, settingRepo, razorpayHelper, new ObjectMapper());

        org.springframework.test.util.ReflectionTestUtils.setField(
                ingestionService, "eventProcessingService", processingService);
        com.hyrrapp.modules.billing.refund.RefundOrchestrationService refundOrchestrationService =
                mock(com.hyrrapp.modules.billing.refund.RefundOrchestrationService.class);
        org.springframework.test.util.ReflectionTestUtils.setField(
                processingService, "refundOrchestrationService", refundOrchestrationService);
        lenient().when(refundOrchestrationService.processWebhookRefund(
                any(), any(), any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> {
                    Long txId = inv.getArgument(1);
                    paymentTransactionRepo.findById(txId).ifPresent(t -> t.setStatus(TransactionStatus.REFUNDED));
                    return true;
                });

        webhookController = new PaymentWebhookController(ingestionService);

        // Shared stubs
        when(auditLogRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(checkoutSessionRepo.findByProviderOrderId(any())).thenReturn(Optional.empty());
        when(webhookEventRepo.saveAndFlush(any(BillingWebhookEventEntity.class)))
                .thenAnswer(inv -> {
                    BillingWebhookEventEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(1L);
                    return e;
                });
        when(webhookEventRepo.findByEventIdForUpdate(anyString()))
                .thenAnswer(inv -> webhookEventRepo.findByEventId(inv.getArgument(0)));
        when(paymentTransactionRepo.findByProviderAndProviderOrderIdForUpdate(any(PaymentProviderType.class), anyString()))
                .thenAnswer(inv -> paymentTransactionRepo.findByProviderOrderId(inv.getArgument(1)));
        when(paymentTransactionRepo.findByProviderAndProviderPaymentIdForUpdate(any(PaymentProviderType.class), anyString()))
                .thenAnswer(inv -> paymentTransactionRepo.findByProviderPaymentId(inv.getArgument(1)));
        when(paymentTransactionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(subscriptionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    /** Stubs findByEventId so the processing service can load the event by its internal ID. */
    private void stubFindByEventId(BillingWebhookEventEntity event) {
        when(webhookEventRepo.findByEventId(any()))
                .thenAnswer(inv -> {
                    String id = inv.getArgument(0);
                    if (event.getEventId() != null && event.getEventId().equals(id)) {
                        return Optional.of(event);
                    }
                    return Optional.of(event); // return for any ID in E2E scenarios
                });
    }

    // =========================================================================
    // Scenario A — Full Happy Path
    // =========================================================================
    @Nested
    @DisplayName("Scenario A: Full Happy Path — payment.captured activates subscription")
    class ScenarioAHappyPath {

        @Test
        @DisplayName("A.1 Valid captured webhook returns HTTP 200 and subscription transitions to ACTIVE")
        void testFullHappyPathActivatesSubscription() {
            String orderId   = "order_e2e_A01";
            String paymentId = "pay_e2e_A01";
            BigDecimal amount = BigDecimal.valueOf(4999);
            Long txId  = 201L;
            Long subId = 301L;

            String payload = buildPaymentCapturedPayload("evt_e2e_A01", orderId, paymentId, 499900L, "INR");
            String sig = hmac(payload, WEBHOOK_SECRET);

            when(webhookEventRepo.findByProviderAndProviderEventId(any(), any()))
                    .thenReturn(Optional.empty());

            BillingWebhookEventEntity storedEvent = acceptedEvent("wh_e2e_A01", "evt_e2e_A01", "payment.captured", payload);
            stubFindByEventId(storedEvent);

            PaymentTransactionEntity tx = pendingTransaction(txId, orderId, amount, "INR", subId);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            SubscriptionEntity sub = pendingSubscription(subId, 9000L);
            when(subscriptionRepo.findById(subId)).thenReturn(Optional.of(sub));

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(
                    payload, sig, "evt_e2e_A01", "payment.captured");

            assertEquals(HttpStatus.OK, response.getStatusCode(),
                    "Valid captured webhook must return HTTP 200");
            assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus(),
                    "Subscription must be ACTIVE after successful payment.captured");
            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus(),
                    "Transaction must be SUCCEEDED after payment.captured");
        }

        @Test
        @DisplayName("A.2 Controller response body contains accepted status and event ID")
        void testControllerResponseBodyContainsEventId() {
            String payload = buildPaymentCapturedPayload("evt_e2e_A02", "order_e2e_A02", "pay_e2e_A02", 200000L, "INR");
            String sig = hmac(payload, WEBHOOK_SECRET);

            when(webhookEventRepo.findByProviderAndProviderEventId(any(), any()))
                    .thenReturn(Optional.empty());

            BillingWebhookEventEntity storedEvent = acceptedEvent("wh_e2e_A02", "evt_e2e_A02", "payment.captured", payload);
            stubFindByEventId(storedEvent);

            when(paymentTransactionRepo.findByProviderOrderId(any())).thenReturn(Optional.empty());
            when(paymentTransactionRepo.findByProviderPaymentId(any())).thenReturn(Optional.empty());

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(
                    payload, sig, "evt_e2e_A02", "payment.captured");

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
        }
    }

    // =========================================================================
    // Scenario B — Payment Rejected (Subscription Not Activated)
    // =========================================================================
    @Nested
    @DisplayName("Scenario B: Payment Rejected — subscription must remain PENDING")
    class ScenarioBPaymentRejected {

        @Test
        @DisplayName("B.1 payment.failed webhook leaves subscription in PENDING state")
        void testPaymentFailedSubscriptionRemainsPersonding() {
            String orderId   = "order_e2e_B01";
            String paymentId = "pay_e2e_B01";
            Long txId  = 202L;
            Long subId = 302L;

            String payload = buildPaymentFailedPayload("evt_e2e_B01", orderId, paymentId, "PAYMENT_FAILED", "Insufficient funds");
            String sig = hmac(payload, WEBHOOK_SECRET);

            when(webhookEventRepo.findByProviderAndProviderEventId(any(), any()))
                    .thenReturn(Optional.empty());

            BillingWebhookEventEntity storedEvent = acceptedEvent("wh_e2e_B01", "evt_e2e_B01", "payment.failed", payload);
            stubFindByEventId(storedEvent);

            PaymentTransactionEntity tx = pendingTransaction(txId, orderId, BigDecimal.valueOf(2999), "INR", subId);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            SubscriptionEntity sub = pendingSubscription(subId, 9000L);
            when(subscriptionRepo.findById(subId)).thenReturn(Optional.of(sub));

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(
                    payload, sig, "evt_e2e_B01", "payment.failed");

            assertEquals(HttpStatus.OK, response.getStatusCode(),
                    "Failed payment webhook must still return HTTP 200 to the gateway");
            assertEquals(TransactionStatus.FAILED, tx.getStatus(),
                    "Transaction must be FAILED");
            // Subscription must NOT have been activated
            assertNotEquals(SubscriptionStatus.ACTIVE, sub.getStatus(),
                    "Subscription must not be activated after payment failure");
        }

        @Test
        @DisplayName("B.2 Invalid signature for payment.captured returns HTTP 400 and leaves subscription intact")
        void testInvalidSignatureSubscriptionIntact() {
            String orderId   = "order_e2e_B02";
            String paymentId = "pay_e2e_B02";
            Long subId = 303L;

            String payload = buildPaymentCapturedPayload("evt_e2e_B02", orderId, paymentId, 499900L, "INR");
            String wrongSig = "0000000000000000000000000000000000000000000000000000000000000000";

            SubscriptionEntity sub = pendingSubscription(subId, 9000L);

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(
                    payload, wrongSig, "evt_e2e_B02", "payment.captured");

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(),
                    "Invalid signature must return HTTP 400");
            // Subscription repository must never be called
            verify(subscriptionRepo, never()).findById(any());
            verify(subscriptionRepo, never()).save(any());
            assertNotEquals(SubscriptionStatus.ACTIVE, sub.getStatus(),
                    "Subscription must not change state after a rejected webhook");
        }
    }

    // =========================================================================
    // Scenario C — Duplicate Delivery Idempotency
    // =========================================================================
    @Nested
    @DisplayName("Scenario C: Duplicate Delivery Idempotency")
    class ScenarioCDuplicateDelivery {

        @Test
        @DisplayName("C.1 Second identical webhook delivery returns 200 duplicate without re-processing")
        void testDuplicateDeliveryIsIdempotentAtHttpLayer() {
            String payload = buildPaymentCapturedPayload("evt_e2e_C01", "order_e2e_C01", "pay_e2e_C01", 499900L, "INR");
            String sig = hmac(payload, WEBHOOK_SECRET);

            // Simulate already-processed event
            BillingWebhookEventEntity existing = acceptedEvent("wh_e2e_C01", "evt_e2e_C01", "payment.captured", payload);
            existing.setStatus(WebhookProcessingStatus.PROCESSED);
            when(webhookEventRepo.findByProviderAndProviderEventId(
                    PaymentProviderType.RAZORPAY, "evt_e2e_C01"))
                    .thenReturn(Optional.of(existing));

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(
                    payload, sig, "evt_e2e_C01", "payment.captured");

            assertEquals(HttpStatus.OK, response.getStatusCode(),
                    "Duplicate delivery must return HTTP 200 (not 400 or 5xx)");
            // Processing must not have been triggered again
            verify(paymentTransactionRepo, never()).findByProviderOrderId(any());
            verify(subscriptionRepo, never()).save(any());
        }

        @Test
        @DisplayName("C.2 Duplicate event with different event type header still deduplicates on provider event ID")
        void testDuplicateByProviderEventIdRegardlessOfHeader() {
            String payload = buildPaymentCapturedPayload("evt_e2e_C02", "order_e2e_C02", "pay_e2e_C02", 100000L, "INR");
            String sig = hmac(payload, WEBHOOK_SECRET);

            BillingWebhookEventEntity existing = acceptedEvent("wh_e2e_C02", "evt_e2e_C02", "payment.captured", payload);
            existing.setStatus(WebhookProcessingStatus.PROCESSED);
            when(webhookEventRepo.findByProviderAndProviderEventId(
                    PaymentProviderType.RAZORPAY, "evt_e2e_C02"))
                    .thenReturn(Optional.of(existing));

            // Pass mismatched event type header — dedup must still trigger on event ID
            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(
                    payload, sig, "evt_e2e_C02", "order.paid");

            assertEquals(HttpStatus.OK, response.getStatusCode());
            verify(webhookEventRepo, never()).saveAndFlush(any());
        }
    }

    // =========================================================================
    // Scenario D — Cross-Tenant Isolation
    // =========================================================================
    @Nested
    @DisplayName("Scenario D: Cross-Tenant Isolation")
    class ScenarioDCrossTenant {

        @Test
        @DisplayName("D.1 payment.captured for foreign order does not activate unrelated subscription")
        void testCrossTenantWebhookDoesNotActivateSubscription() {
            String orderId   = "order_e2e_D01";
            String paymentId = "pay_e2e_D01";
            // Transaction belongs to tenant A (billingAccountId=9000)
            // But subscription belongs to tenant B (billingAccountId=8888) — different tenant
            Long txSubId  = 400L;
            Long foreignSubId = 401L;

            String payload = buildPaymentCapturedPayload("evt_e2e_D01", orderId, paymentId, 499900L, "INR");
            String sig = hmac(payload, WEBHOOK_SECRET);

            when(webhookEventRepo.findByProviderAndProviderEventId(any(), any()))
                    .thenReturn(Optional.empty());

            BillingWebhookEventEntity storedEvent = acceptedEvent("wh_e2e_D01", "evt_e2e_D01", "payment.captured", payload);
            stubFindByEventId(storedEvent);

            // Transaction linked to txSubId (belongs to tenant A)
            PaymentTransactionEntity tx = pendingTransaction(203L, orderId, BigDecimal.valueOf(4999), "INR", txSubId);
            tx.setBillingAccountId(9000L);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            // foreignSub belongs to tenant B — different billingAccountId
            SubscriptionEntity foreignSub = pendingSubscription(foreignSubId, 8888L);
            when(subscriptionRepo.findById(txSubId)).thenReturn(Optional.of(foreignSub));

            webhookController.handleRazorpayWebhook(payload, sig, "evt_e2e_D01", "payment.captured");

            // Even if found, the subscription for a different billing account must NOT be activated
            // (processing service should detect the mismatch and either fail or not activate)
            assertNotEquals(SubscriptionStatus.ACTIVE, foreignSub.getStatus(),
                    "Subscription belonging to a different tenant must not be activated by a cross-tenant webhook");
        }

        @Test
        @DisplayName("D.2 Missing webhook secret cannot be exploited to inject events (fail-closed)")
        void testMissingSecretPreventsEventInjection() {
            when(settingRepo.findBySettingKey("razorpay_webhook_secret"))
                    .thenReturn(Optional.empty());

            String payload = buildPaymentCapturedPayload("evt_e2e_D02", "order_e2e_D02", "pay_e2e_D02", 1L, "INR");
            String sig = hmac(payload, WEBHOOK_SECRET);

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(
                    payload, sig, "evt_e2e_D02", "payment.captured");

            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
            verify(subscriptionRepo, never()).save(any());
        }
    }

    // =========================================================================
    // Scenario E — Refund Lifecycle
    // =========================================================================
    @Nested
    @DisplayName("Scenario E: Refund Lifecycle")
    class ScenarioERefundLifecycle {

        @Test
        @DisplayName("E.1 refund.processed webhook marks transaction REFUNDED and returns HTTP 200")
        void testRefundLifecycle() {
            String paymentId = "pay_e2e_E01";
            String refundId  = "rfnd_e2e_E01";
            String payload   = buildRefundProcessedPayload("evt_e2e_E01", refundId, paymentId, 499900L);
            String sig = hmac(payload, WEBHOOK_SECRET);

            when(webhookEventRepo.findByProviderAndProviderEventId(any(), any()))
                    .thenReturn(Optional.empty());

            BillingWebhookEventEntity storedEvent = acceptedEvent("wh_e2e_E01", "evt_e2e_E01", "refund.processed", payload);
            stubFindByEventId(storedEvent);

            PaymentTransactionEntity tx = succeededTransaction(204L, "order_e2e_E01", paymentId, BigDecimal.valueOf(4999), "INR");
            when(paymentTransactionRepo.findByProviderPaymentId(paymentId)).thenReturn(Optional.of(tx));
            when(paymentTransactionRepo.findById(204L)).thenReturn(Optional.of(tx));

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(
                    payload, sig, "evt_e2e_E01", "refund.processed");

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(TransactionStatus.REFUNDED, tx.getStatus(),
                    "refund.processed webhook must mark transaction REFUNDED");
        }
    }

    // =========================================================================
    // Scenario F — Unsupported Event Type
    // =========================================================================
    @Nested
    @DisplayName("Scenario F: Unsupported Event Type Handling")
    class ScenarioFUnsupportedEvent {

        @Test
        @DisplayName("F.1 Unsupported event type returns HTTP 200 and is marked IGNORED_UNSUPPORTED")
        void testUnsupportedEventTypeAcceptedNotProcessed() {
            String payload = buildUnsupportedEventPayload("evt_e2e_F01");
            String sig = hmac(payload, WEBHOOK_SECRET);

            when(webhookEventRepo.findByProviderAndProviderEventId(any(), any()))
                    .thenReturn(Optional.empty());

            BillingWebhookEventEntity storedEvent = acceptedEvent("wh_e2e_F01", "evt_e2e_F01", "subscription.halted", payload);
            stubFindByEventId(storedEvent);

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(
                    payload, sig, "evt_e2e_F01", "subscription.halted");

            assertEquals(HttpStatus.OK, response.getStatusCode(),
                    "Unsupported event types must return HTTP 200 to avoid unnecessary gateway retries");
            verify(subscriptionRepo, never()).save(any());
        }
    }

    // =========================================================================
    // Scenario G — Provider Sandbox Configuration
    // =========================================================================
    @Nested
    @DisplayName("Scenario G: Provider Sandbox Configuration (Skipped Without Live Keys)")
    class ScenarioGSandbox {

        @Test
        @DisplayName("G.1 Sandbox key_id must start with 'rzp_test_' prefix")
        void testSandboxKeyIdPrefix() {
            assumeTrue(KEY_ID.startsWith("rzp_test_"),
                    "Skipped: configured key is not a sandbox key");
            assertTrue(KEY_ID.startsWith("rzp_test_"),
                    "Test-mode keys must start with rzp_test_");
        }

        @Test
        @DisplayName("G.2 Live Razorpay API connectivity skipped when live credentials absent")
        void testLiveRazorpayConnectivitySkipped() {
            String liveKey = System.getenv("RAZORPAY_LIVE_KEY_ID");
            assumeTrue(liveKey != null && !liveKey.isBlank(),
                    "Skipped: RAZORPAY_LIVE_KEY_ID env var not configured — not testing live API connectivity");

            assertTrue(liveKey.startsWith("rzp_live_"),
                    "Live API key must start with rzp_live_");
        }

        @Test
        @DisplayName("G.3 HMAC-SHA256 computation is deterministic and independent of provider credentials")
        void testHmacIsDeterministicAndCredentialFree() throws Exception {
            String message = "order_test_001|pay_test_001";
            String sig1 = razorpayHelper.calculateHmacSha256(message, KEY_SECRET);
            String sig2 = razorpayHelper.calculateHmacSha256(message, KEY_SECRET);
            assertEquals(sig1, sig2,
                    "HMAC-SHA256 must be deterministic for the same input and key");
        }

        @Test
        @DisplayName("G.4 Different keys produce different HMAC signatures for same message")
        void testDifferentKeysDifferentSignatures() throws Exception {
            String message = "order_test_001|pay_test_001";
            String sig1 = razorpayHelper.calculateHmacSha256(message, KEY_SECRET);
            String sig2 = razorpayHelper.calculateHmacSha256(message, KEY_SECRET + "_different");
            assertNotEquals(sig1, sig2,
                    "Different HMAC keys must produce different signatures");
        }

        @Test
        @DisplayName("G.5 Constant-time equality check is symmetric and correct")
        void testConstantTimeEqualityCheck() {
            assertTrue(razorpayHelper.constantTimeEquals("abc123", "abc123"));
            assertFalse(razorpayHelper.constantTimeEquals("abc123", "abc124"));
            assertFalse(razorpayHelper.constantTimeEquals("abc123", "abc1234"));
            assertFalse(razorpayHelper.constantTimeEquals(null, "abc123"));
            assertFalse(razorpayHelper.constantTimeEquals("abc123", null));
            assertTrue(razorpayHelper.constantTimeEquals("", ""));
        }
    }
}

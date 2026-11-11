package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.controller.PaymentWebhookAdminController;
import com.hyrrapp.modules.billing.controller.PaymentWebhookController;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.webhook.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("Module 14: Durable Webhook Ingestion & Signature Verification Engine Tests")
class DurableWebhookIngestionSecurityTest {

    private RazorpayHelperService razorpayHelper;
    private BillingWebhookEventRepository webhookEventRepository;
    private BillingSettingRepository settingRepository;
    private PaymentTransactionRepository paymentTransactionRepository;
    private CheckoutSessionRepository checkoutSessionRepository;
    private SubscriptionRepository subscriptionRepository;
    private SubscriptionActivationGuard subscriptionActivationGuard;
    private SuperAdminBillingService superAdminBillingService;
    private RefundRepository refundRepository;
    private BillingAuditLogRepository auditLogRepository;
    private BillingOwnershipGuard billingOwnershipGuard;
    private com.hyrrapp.modules.billing.renewal.SubscriptionRenewalService subscriptionRenewalService;
    private ObjectMapper objectMapper;

    private WebhookIngestionServiceImpl ingestionService;
    private WebhookEventProcessingServiceImpl processingService;
    private PaymentWebhookController webhookController;
    private PaymentWebhookAdminController adminController;

    private final String WEBHOOK_SECRET = "whsec_test_secret_9876543210fedcba";

    @BeforeEach
    void setUp() {
        razorpayHelper = new RazorpayHelperService();
        webhookEventRepository = mock(BillingWebhookEventRepository.class);
        settingRepository = mock(BillingSettingRepository.class);
        paymentTransactionRepository = mock(PaymentTransactionRepository.class);
        checkoutSessionRepository = mock(CheckoutSessionRepository.class);
        subscriptionRepository = mock(SubscriptionRepository.class);
        subscriptionActivationGuard = mock(SubscriptionActivationGuard.class);
        superAdminBillingService = mock(SuperAdminBillingService.class);
        refundRepository = mock(RefundRepository.class);
        auditLogRepository = mock(BillingAuditLogRepository.class);
        billingOwnershipGuard = mock(BillingOwnershipGuard.class);
        subscriptionRenewalService = mock(com.hyrrapp.modules.billing.renewal.SubscriptionRenewalService.class);
        lenient().when(subscriptionRenewalService.confirmCapturedRenewalPayment(anyLong(), anyString())).thenReturn(true);
        objectMapper = new ObjectMapper();

        // Production processing uses provider scoped row locks. Delegate those
        // lookups to the existing test stubs so individual scenarios stay focused.
        lenient().when(webhookEventRepository.findByEventIdForUpdate(any()))
                .thenAnswer(inv -> webhookEventRepository.findByEventId(inv.getArgument(0)));
        lenient().when(paymentTransactionRepository.findByProviderAndProviderOrderIdForUpdate(any(), any()))
                .thenAnswer(inv -> paymentTransactionRepository.findByProviderOrderId(inv.getArgument(1)));
        lenient().when(paymentTransactionRepository.findByProviderAndProviderPaymentIdForUpdate(any(), any()))
                .thenAnswer(inv -> paymentTransactionRepository.findByProviderPaymentId(inv.getArgument(1)));
        lenient().when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(subscriptionRenewalService.confirmCapturedRenewalPayment(anyLong(), anyString())).thenReturn(true);

        when(settingRepository.findBySettingKey("razorpay_webhook_secret"))
                .thenReturn(Optional.of(BillingSettingEntity.builder()
                        .settingKey("razorpay_webhook_secret")
                        .settingValue(WEBHOOK_SECRET)
                        .build()));

        ingestionService = new WebhookIngestionServiceImpl(
                webhookEventRepository,
                settingRepository,
                razorpayHelper,
                objectMapper
        );

        processingService = new WebhookEventProcessingServiceImpl(
                webhookEventRepository,
                paymentTransactionRepository,
                checkoutSessionRepository,
                subscriptionRepository,
                subscriptionActivationGuard,
                superAdminBillingService,
                refundRepository,
                auditLogRepository,
                objectMapper
        );
        InvoiceRepository invoiceRepository = mock(InvoiceRepository.class);
        com.hyrrapp.modules.billing.payment.service.PaymentAllocationService allocationService =
                mock(com.hyrrapp.modules.billing.payment.service.PaymentAllocationService.class);
        lenient().when(invoiceRepository.findByTransactionId(anyLong())).thenReturn(Optional.empty());
        lenient().when(superAdminBillingService.generateInvoice(any(PaymentTransactionEntity.class))).thenAnswer(inv -> {
            PaymentTransactionEntity tx = inv.getArgument(0);
            return InvoiceEntity.builder()
                    .id(2000L + tx.getId())
                    .invoiceNumber("INV-TEST-" + tx.getId())
                    .billingAccountId(tx.getBillingAccountId())
                    .currency(tx.getCurrency())
                    .totalAmount(tx.getAmount())
                    .status(InvoiceStatus.PAID)
                    .build();
        });
        org.springframework.test.util.ReflectionTestUtils.setField(processingService, "invoiceRepository", invoiceRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(processingService, "paymentAllocationService", allocationService);
        org.springframework.test.util.ReflectionTestUtils.setField(processingService, "entitlementProvisioningService",
                mock(com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService.class));
        org.springframework.test.util.ReflectionTestUtils.setField(
                processingService, "subscriptionRenewalService", subscriptionRenewalService
        );

        // Inject processing service into ingestion service
        org.springframework.test.util.ReflectionTestUtils.setField(
                ingestionService, "eventProcessingService", processingService
        );

        webhookController = new PaymentWebhookController(ingestionService);
        adminController = new PaymentWebhookAdminController(
                webhookEventRepository,
                processingService,
                billingOwnershipGuard
        );
    }

    private String buildRazorpayPayload(String eventId, String eventType, String orderId, String paymentId, long amountPaise, String currency) {
        return """
        {
          "id": "%s",
          "entity": "event",
          "event": "%s",
          "payload": {
            "payment": {
              "entity": {
                "id": "%s",
                "entity": "payment",
                "amount": %d,
                "currency": "%s",
                "status": "captured",
                "order_id": "%s"
              }
            }
          }
        }
        """.formatted(eventId, eventType, paymentId, amountPaise, currency, orderId);
    }

    private String calculateHmac(String payload, String secret) {
        try {
            return razorpayHelper.calculateHmacSha256(payload, secret);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Nested
    @DisplayName("1. Signature Verification & Ingestion Security Tests")
    class SignatureAndIngestionTests {

        @Test
        @DisplayName("1.1 Valid signature is accepted and durably persisted with status ACCEPTED")
        void testValidSignatureAcceptedAndDurablyPersisted() {
            String rawPayload = buildRazorpayPayload("evt_valid_1", "payment.captured", "order_test_101", "pay_test_101", 299900, "INR");
            String signature = calculateHmac(rawPayload, WEBHOOK_SECRET);

            when(webhookEventRepository.findByProviderAndProviderEventId(PaymentProviderType.RAZORPAY, "evt_valid_1"))
                    .thenReturn(Optional.empty());

            when(webhookEventRepository.saveAndFlush(any(BillingWebhookEventEntity.class)))
                    .thenAnswer(inv -> {
                        BillingWebhookEventEntity e = inv.getArgument(0);
                        e.setId(1L);
                        return e;
                    });

            when(webhookEventRepository.findByEventId(any()))
                    .thenAnswer(inv -> Optional.of(BillingWebhookEventEntity.builder()
                            .id(1L)
                            .eventId(inv.getArgument(0))
                            .provider(PaymentProviderType.RAZORPAY)
                            .providerEventId("evt_valid_1")
                            .eventType("payment.captured")
                            .status(WebhookProcessingStatus.PROCESSED)
                            .rawPayload(rawPayload)
                            .build()));

            ResponseEntity<ApiResponse<Map<String, Object>>> response = webhookController.handleRazorpayWebhook(
                    rawPayload, signature, "evt_valid_1", "payment.captured"
            );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertTrue(response.getBody().isSuccess());
            assertEquals("accepted", response.getBody().getData().get("status"));

            ArgumentCaptor<BillingWebhookEventEntity> captor = ArgumentCaptor.forClass(BillingWebhookEventEntity.class);
            verify(webhookEventRepository, atLeastOnce()).saveAndFlush(captor.capture());
            BillingWebhookEventEntity saved = captor.getAllValues().get(0);

            assertEquals(PaymentProviderType.RAZORPAY, saved.getProvider());
            assertEquals("evt_valid_1", saved.getProviderEventId());
            assertEquals("payment.captured", saved.getEventType());
            assertTrue(saved.isSignatureValid());
            assertEquals(signature, saved.getSignature());
        }

        @Test
        @DisplayName("1.2 Invalid signature is rejected with HTTP 400 Bad Request")
        void testInvalidSignatureRejectedWithBadRequest() {
            String rawPayload = buildRazorpayPayload("evt_bad_sig", "payment.captured", "order_test_102", "pay_test_102", 299900, "INR");
            String tamperedSignature = "invalid_signature_hex_0123456789abcdef";

            ResponseEntity<ApiResponse<Map<String, Object>>> response = webhookController.handleRazorpayWebhook(
                    rawPayload, tamperedSignature, "evt_bad_sig", "payment.captured"
            );

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertFalse(response.getBody().isSuccess());
            assertTrue(response.getBody().getMessage().contains("Invalid webhook signature"));

            verify(webhookEventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("1.3 Missing signature header is rejected with HTTP 400 Bad Request")
        void testMissingSignatureRejectedWithBadRequest() {
            String rawPayload = buildRazorpayPayload("evt_no_sig", "payment.captured", "order_test_103", "pay_test_103", 299900, "INR");

            ResponseEntity<ApiResponse<Map<String, Object>>> response = webhookController.handleRazorpayWebhook(
                    rawPayload, null, "evt_no_sig", "payment.captured"
            );

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertFalse(response.getBody().isSuccess());
            verify(webhookEventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("1.4 Tampered payload bytes against valid signature fails authentication")
        void testTamperedPayloadRejected() {
            String originalPayload = buildRazorpayPayload("evt_tamper_1", "payment.captured", "order_test_104", "pay_test_104", 299900, "INR");
            String signature = calculateHmac(originalPayload, WEBHOOK_SECRET);

            String tamperedPayload = originalPayload.replace("299900", "100"); // Attacker alters amount

            ResponseEntity<ApiResponse<Map<String, Object>>> response = webhookController.handleRazorpayWebhook(
                    tamperedPayload, signature, "evt_tamper_1", "payment.captured"
            );

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertFalse(response.getBody().isSuccess());
            verify(webhookEventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("1.5 Missing webhook secret strictly fails closed with HTTP 503")
        void testMissingWebhookSecretFailsClosed() {
            when(settingRepository.findBySettingKey("razorpay_webhook_secret"))
                    .thenReturn(Optional.empty());

            String rawPayload = buildRazorpayPayload("evt_no_sec", "payment.captured", "order_test_105", "pay_test_105", 299900, "INR");
            String signature = "any_signature";

            ResponseEntity<ApiResponse<Map<String, Object>>> response = webhookController.handleRazorpayWebhook(
                    rawPayload, signature, "evt_no_sec", "payment.captured"
            );

            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
            assertFalse(response.getBody().isSuccess());
            assertTrue(response.getBody().getMessage().contains("Webhook secret not configured"));
            verify(webhookEventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("1.6 Payload exceeding 256KB size limit is rejected with HTTP 400")
        void testPayloadExceedingSizeLimitRejected() {
            String largePadding = "x".repeat(300_000);
            String oversizedPayload = "{\"id\":\"evt_large\",\"event\":\"payment.captured\",\"pad\":\"" + largePadding + "\"}";
            String signature = calculateHmac(oversizedPayload, WEBHOOK_SECRET);

            ResponseEntity<ApiResponse<Map<String, Object>>> response = webhookController.handleRazorpayWebhook(
                    oversizedPayload, signature, "evt_large", "payment.captured"
            );

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertFalse(response.getBody().isSuccess());
            assertTrue(response.getBody().getMessage().contains("exceeds maximum size limit"));
            verify(webhookEventRepository, never()).saveAndFlush(any());
        }
    }

    @Nested
    @DisplayName("2. Durable Ingestion & Deduplication Tests")
    class DurableIngestionAndDeduplicationTests {

        @Test
        @DisplayName("2.1 Duplicate provider event delivery returns 200 OK without repeating side-effects")
        void testDuplicateProviderEventDeliveryHandledIdempotently() {
            String rawPayload = buildRazorpayPayload("evt_dup_001", "payment.captured", "order_dup_001", "pay_dup_001", 299900, "INR");
            String signature = calculateHmac(rawPayload, WEBHOOK_SECRET);

            BillingWebhookEventEntity existingEvent = BillingWebhookEventEntity.builder()
                    .id(42L)
                    .eventId("wh_evt_existing42")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_dup_001")
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.PROCESSED)
                    .signatureValid(true)
                    .build();

            when(webhookEventRepository.findByProviderAndProviderEventId(PaymentProviderType.RAZORPAY, "evt_dup_001"))
                    .thenReturn(Optional.of(existingEvent));

            ResponseEntity<ApiResponse<Map<String, Object>>> response = webhookController.handleRazorpayWebhook(
                    rawPayload, signature, "evt_dup_001", "payment.captured"
            );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertTrue(response.getBody().isSuccess());
            assertEquals("duplicate", response.getBody().getData().get("status"));
            assertEquals("wh_evt_existing42", response.getBody().getData().get("eventId"));

            // Verify no new event was inserted
            verify(webhookEventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("2.2 Concurrent duplicate delivery caught by database unique constraint handled cleanly")
        void testConcurrentDuplicateDeliveryCaughtByUniqueConstraint() {
            String rawPayload = buildRazorpayPayload("evt_concurrent_01", "payment.captured", "order_conc_01", "pay_conc_01", 299900, "INR");
            String signature = calculateHmac(rawPayload, WEBHOOK_SECRET);

            when(webhookEventRepository.findByProviderAndProviderEventId(PaymentProviderType.RAZORPAY, "evt_concurrent_01"))
                    .thenReturn(Optional.empty()) // First check during concurrency
                    .thenReturn(Optional.of(BillingWebhookEventEntity.builder()
                            .id(99L)
                            .eventId("wh_evt_race99")
                            .provider(PaymentProviderType.RAZORPAY)
                            .providerEventId("evt_concurrent_01")
                            .status(WebhookProcessingStatus.ACCEPTED)
                            .build()));

            when(webhookEventRepository.saveAndFlush(any()))
                    .thenThrow(new org.springframework.dao.DataIntegrityViolationException("Unique index violation: uq_billing_webhook_provider_event"));

            ResponseEntity<ApiResponse<Map<String, Object>>> response = webhookController.handleRazorpayWebhook(
                    rawPayload, signature, "evt_concurrent_01", "payment.captured"
            );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("duplicate", response.getBody().getData().get("status"));
        }
    }

    @Nested
    @DisplayName("3. Event Processing & Financial Invariants Tests")
    class EventProcessingAndFinancialInvariantTests {

        @Test
        @DisplayName("Captured renewal payment reconciles through renewal service without activation side effects")
        void testCapturedRenewalPaymentUsesRenewalReconciliation() {
            String rawPayload = buildRazorpayPayload("evt_renew_01", "payment.captured", "order_renew_01", "pay_renew_01", 499900, "INR");
            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(2L)
                    .eventId("wh_evt_renew01")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_renew_01")
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .build();
            when(webhookEventRepository.findByEventId("wh_evt_renew01")).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(901L)
                    .transactionNo("TXN-REN-901")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_renew_01")
                    .amount(new BigDecimal("4999.00"))
                    .currency("INR")
                    .status(TransactionStatus.PENDING)
                    .transactionType(TransactionType.SUBSCRIPTION_RENEWAL)
                    .subscriptionId(501L)
                    .billingAccountId(1001L)
                    .build();
            when(paymentTransactionRepository.findByProviderOrderId("order_renew_01")).thenReturn(Optional.of(tx));
            when(subscriptionRepository.findById(501L)).thenReturn(Optional.of(SubscriptionEntity.builder()
                    .id(501L).billingAccountId(1001L).status(SubscriptionStatus.ACTIVE).build()));
            when(subscriptionRenewalService.confirmCapturedRenewalPayment(901L, "wh_evt_renew01")).thenReturn(true);

            BillingWebhookEventEntity processed = processingService.processEvent("wh_evt_renew01");

            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
            assertEquals(WebhookProcessingStatus.PROCESSED, processed.getStatus());
            verify(subscriptionRenewalService).confirmCapturedRenewalPayment(901L, "wh_evt_renew01");
            verify(subscriptionRepository, never()).save(any(SubscriptionEntity.class));
        }

        @Test
        @DisplayName("3.1 payment.captured reconciles transaction, validates exact amount/currency, and activates subscription")
        void testPaymentCapturedReconcilesTransactionAndActivatesSubscription() {
            String rawPayload = buildRazorpayPayload("evt_proc_01", "payment.captured", "order_proc_01", "pay_proc_01", 299900, "INR");

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(1L)
                    .eventId("wh_evt_proc01")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_proc_01")
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .build();

            when(webhookEventRepository.findByEventId("wh_evt_proc01")).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(101L)
                    .transactionNo("TXN-101")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_proc_01")
                    .amount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .status(TransactionStatus.PENDING)
                    .subscriptionId(501L)
                    .billingAccountId(1001L)
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId("order_proc_01")).thenReturn(Optional.of(tx));

            CheckoutSessionEntity session = CheckoutSessionEntity.builder()
                    .id(201L)
                    .checkoutReference("chk_ref_201")
                    .status(CheckoutStatus.PAYMENT_PENDING)
                    .subscriptionId(501L)
                    .billingAccountId(1001L)
                    .build();

            when(checkoutSessionRepository.findByProviderOrderId("order_proc_01")).thenReturn(Optional.of(session));

            SubscriptionEntity subscription = SubscriptionEntity.builder()
                    .id(501L)
                    .status(SubscriptionStatus.INCOMPLETE)
                    .billingAccountId(1001L)
                    .build();

            when(subscriptionRepository.findById(501L)).thenReturn(Optional.of(subscription));

            BillingWebhookEventEntity processed = processingService.processEvent("wh_evt_proc01");

            assertEquals(WebhookProcessingStatus.PROCESSED, processed.getStatus());
            assertNotNull(processed.getProcessedAt());
            assertEquals("order_proc_01", processed.getProviderOrderId());
            assertEquals("pay_proc_01", processed.getProviderPaymentId());

            // Verify transaction updated to SUCCEEDED with verified outcome
            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
            assertEquals("pay_proc_01", tx.getProviderPaymentId());
            assertEquals(PaymentVerificationOutcome.VERIFIED_SUCCESS.name(), tx.getVerificationOutcome());
            assertEquals("WEBHOOK_HMAC_SHA256", tx.getVerificationMethod());

            // Verify subscription activation guard invoked
            verify(subscriptionActivationGuard).assertPaymentVerifiedBeforeActivation(tx);
            verify(subscriptionActivationGuard).assertCheckoutSessionVerifiedBeforeActivation(session);

            // Verify subscription transitioned to ACTIVE
            assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
            assertEquals(CheckoutStatus.COMPLETED, session.getStatus());
        }

        @Test
        @DisplayName("3.2 payment.captured with amount mismatch fails closed and does not activate subscription")
        void testPaymentCapturedAmountMismatchFailsClosed() {
            // Webhook claims ₹1.00 (100 paise) while transaction is ₹2999.00
            String rawPayload = buildRazorpayPayload("evt_amt_mismatch", "payment.captured", "order_amt_01", "pay_amt_01", 100, "INR");

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(2L)
                    .eventId("wh_evt_amt01")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_amt_mismatch")
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .build();

            when(webhookEventRepository.findByEventId("wh_evt_amt01")).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(102L)
                    .transactionNo("TXN-102")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_amt_01")
                    .amount(new BigDecimal("2999.00")) // Expected ₹2999.00
                    .currency("INR")
                    .status(TransactionStatus.PENDING)
                    .subscriptionId(502L)
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId("order_amt_01")).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity processed = processingService.processEvent("wh_evt_amt01");

            assertEquals(WebhookProcessingStatus.FAILED, processed.getStatus());
            assertEquals("AMOUNT_MISMATCH", processed.getFailureCategory());
            assertTrue(processed.getFailureReason().contains("Authoritative amount mismatch"));

            // Transaction must NOT be marked SUCCEEDED
            assertEquals(TransactionStatus.PENDING, tx.getStatus());
            verify(subscriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("3.3 payment.captured with currency mismatch fails closed")
        void testPaymentCapturedCurrencyMismatchFailsClosed() {
            // Webhook reports USD while transaction expects INR
            String rawPayload = buildRazorpayPayload("evt_curr_mismatch", "payment.captured", "order_curr_01", "pay_curr_01", 299900, "USD");

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(3L)
                    .eventId("wh_evt_curr01")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_curr_mismatch")
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .build();

            when(webhookEventRepository.findByEventId("wh_evt_curr01")).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(103L)
                    .transactionNo("TXN-103")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_curr_01")
                    .amount(new BigDecimal("2999.00"))
                    .currency("INR") // Expected INR
                    .status(TransactionStatus.PENDING)
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId("order_curr_01")).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity processed = processingService.processEvent("wh_evt_curr01");

            assertEquals(WebhookProcessingStatus.FAILED, processed.getStatus());
            assertEquals("CURRENCY_MISMATCH", processed.getFailureCategory());
            assertEquals(TransactionStatus.PENDING, tx.getStatus());
            verify(subscriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("3.4 payment.failed transitions transaction to FAILED without granting paid access")
        void testPaymentFailedTransitionsTransactionToFailed() {
            String rawPayload = """
            {
              "id": "evt_fail_01",
              "entity": "event",
              "event": "payment.failed",
              "payload": {
                "payment": {
                  "entity": {
                    "id": "pay_fail_01",
                    "order_id": "order_fail_01",
                    "error_code": "BAD_REQUEST_ERROR",
                    "error_description": "Card declined by issuing bank"
                  }
                }
              }
            }
            """;

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(4L)
                    .eventId("wh_evt_fail01")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_fail_01")
                    .eventType("payment.failed")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .build();

            when(webhookEventRepository.findByEventId("wh_evt_fail01")).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(104L)
                    .transactionNo("TXN-104")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_fail_01")
                    .status(TransactionStatus.PENDING)
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId("order_fail_01")).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity processed = processingService.processEvent("wh_evt_fail01");

            assertEquals(WebhookProcessingStatus.PROCESSED, processed.getStatus());
            assertEquals(TransactionStatus.FAILED, tx.getStatus());
            assertEquals("BAD_REQUEST_ERROR", tx.getFailureCode());
            verify(subscriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("3.5 Stale payment.failed notification does not revert already SUCCEEDED transaction")
        void testStalePaymentFailedDoesNotRevertSucceededTransaction() {
            String rawPayload = """
            {
              "id": "evt_stale_fail",
              "entity": "event",
              "event": "payment.failed",
              "payload": {
                "payment": {
                  "entity": {
                    "id": "pay_stale_fail",
                    "order_id": "order_stale_01",
                    "error_code": "DECLINED",
                    "error_description": "Stale late-arriving failure"
                  }
                }
              }
            }
            """;

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(5L)
                    .eventId("wh_evt_stale01")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_stale_fail")
                    .eventType("payment.failed")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .build();

            when(webhookEventRepository.findByEventId("wh_evt_stale01")).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(105L)
                    .transactionNo("TXN-105")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_stale_01")
                    .status(TransactionStatus.SUCCEEDED) // Already succeeded!
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId("order_stale_01")).thenReturn(Optional.of(tx));

            BillingWebhookEventEntity processed = processingService.processEvent("wh_evt_stale01");

            assertEquals(WebhookProcessingStatus.PROCESSED, processed.getStatus());
            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus(), "Transaction state must not be downgraded by stale failure");
        }

        @Test
        @DisplayName("3.6 Unsupported event type is safely recorded as IGNORED_UNSUPPORTED without error")
        void testUnsupportedEventTypeSafelyIgnored() {
            String rawPayload = "{\"id\":\"evt_other\",\"event\":\"virtual_account.created\",\"payload\":{}}";

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(6L)
                    .eventId("wh_evt_other01")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_other")
                    .eventType("virtual_account.created")
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .build();

            when(webhookEventRepository.findByEventId("wh_evt_other01")).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingWebhookEventEntity processed = processingService.processEvent("wh_evt_other01");

            assertEquals(WebhookProcessingStatus.IGNORED_UNSUPPORTED, processed.getStatus());
            assertEquals("UNSUPPORTED_EVENT_TYPE", processed.getFailureCategory());
        }
    }

    @Nested
    @DisplayName("4. Retry, Backoff, and Dead-Letter Recovery Tests")
    class RetryAndDeadLetterTests {

        @Test
        @DisplayName("4.1 Transient processing error schedules retry with exponential backoff")
        void testTransientProcessingErrorSchedulesRetry() {
            String rawPayload = buildRazorpayPayload("evt_transient", "payment.captured", "order_transient", "pay_transient", 299900, "INR");

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(7L)
                    .eventId("wh_evt_transient")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_transient")
                    .eventType("payment.captured")
                    .attemptCount(0)
                    .maxAttempts(5)
                    .status(WebhookProcessingStatus.ACCEPTED)
                    .rawPayload(rawPayload)
                    .build();

            when(webhookEventRepository.findByEventId("wh_evt_transient")).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            // Simulate transient DB failure during lookup
            when(paymentTransactionRepository.findByProviderOrderId("order_transient"))
                    .thenThrow(new org.springframework.dao.QueryTimeoutException("Database connection timeout"));

            BillingWebhookEventEntity retried = processingService.processEvent("wh_evt_transient");

            assertEquals(WebhookProcessingStatus.RETRY_SCHEDULED, retried.getStatus());
            assertEquals(1, retried.getAttemptCount());
            assertEquals("TRANSIENT_PROCESSING_ERROR", retried.getFailureCategory());
            assertNotNull(retried.getNextRetryAt());
            assertTrue(retried.getNextRetryAt().isAfter(LocalDateTime.now().minusSeconds(1)));
        }

        @Test
        @DisplayName("4.2 Reaching max attempts transitions event to DEAD_LETTERED")
        void testReachingMaxAttemptsTransitionsToDeadLettered() {
            String rawPayload = buildRazorpayPayload("evt_exhausted", "payment.captured", "order_exhausted", "pay_exhausted", 299900, "INR");

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(8L)
                    .eventId("wh_evt_exhausted")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_exhausted")
                    .eventType("payment.captured")
                    .attemptCount(4) // Reaching 5th attempt
                    .maxAttempts(5)
                    .status(WebhookProcessingStatus.RETRY_SCHEDULED)
                    .rawPayload(rawPayload)
                    .build();

            when(webhookEventRepository.findByEventId("wh_evt_exhausted")).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            when(paymentTransactionRepository.findByProviderOrderId("order_exhausted"))
                    .thenThrow(new RuntimeException("Downstream timeout"));

            BillingWebhookEventEntity deadLettered = processingService.processEvent("wh_evt_exhausted");

            assertEquals(WebhookProcessingStatus.DEAD_LETTERED, deadLettered.getStatus());
            assertEquals(5, deadLettered.getAttemptCount());
            assertEquals("MAX_RETRIES_EXHAUSTED", deadLettered.getFailureCategory());
        }

        @Test
        @DisplayName("4.3 Super Admin manual retry resets state and re-processes dead-lettered event")
        void testSuperAdminManualRetry() {
            String rawPayload = buildRazorpayPayload("evt_manual_retry", "payment.captured", "order_mretry_01", "pay_mretry_01", 299900, "INR");

            BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                    .id(9L)
                    .eventId("wh_evt_mretry01")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId("evt_manual_retry")
                    .eventType("payment.captured")
                    .attemptCount(5)
                    .status(WebhookProcessingStatus.DEAD_LETTERED)
                    .rawPayload(rawPayload)
                    .build();

            when(webhookEventRepository.findByEventId("wh_evt_mretry01")).thenReturn(Optional.of(event));
            when(webhookEventRepository.findById(9L)).thenReturn(Optional.of(event));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(109L)
                    .transactionNo("TXN-109")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_mretry_01")
                    .amount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .status(TransactionStatus.PENDING)
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId("order_mretry_01")).thenReturn(Optional.of(tx));

            Authentication auth = mock(Authentication.class);
            when(auth.getName()).thenReturn("superadmin@hyrrapp.com");

            ResponseEntity<ApiResponse<BillingWebhookEventEntity>> response = adminController.retryWebhookEvent(9L, auth);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertTrue(response.getBody().isSuccess());
            assertEquals(WebhookProcessingStatus.PROCESSED, response.getBody().getData().getStatus());
            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
        }
    }

    @Nested
    @DisplayName("5. Super Admin API & Authorization Tests")
    class SuperAdminApiAndAuthorizationTests {

        @Test
        @DisplayName("5.1 Super Admin can list paginated webhook events and view live statistics")
        void testSuperAdminCanListAndStats() {
            Authentication auth = mock(Authentication.class);
            when(auth.getName()).thenReturn("superadmin@hyrrapp.com");

            List<BillingWebhookEventEntity> events = List.of(
                    BillingWebhookEventEntity.builder().id(1L).eventId("wh_1").status(WebhookProcessingStatus.PROCESSED).build(),
                    BillingWebhookEventEntity.builder().id(2L).eventId("wh_2").status(WebhookProcessingStatus.DEAD_LETTERED).build()
            );
            Page<BillingWebhookEventEntity> page = new PageImpl<>(events, PageRequest.of(0, 20), 2);

            when(webhookEventRepository.findAllByOrderByCreatedAtDesc(any(PageRequest.class))).thenReturn(page);
            when(webhookEventRepository.count()).thenReturn(2L);
            when(webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSED)).thenReturn(1L);
            when(webhookEventRepository.countByStatus(WebhookProcessingStatus.DEAD_LETTERED)).thenReturn(1L);

            // Test list
            ResponseEntity<ApiResponse<Map<String, Object>>> listResp = adminController.listWebhookEvents(0, 20, null, null, auth);
            assertEquals(HttpStatus.OK, listResp.getStatusCode());
            assertEquals(2L, listResp.getBody().getData().get("totalElements"));

            // Test stats
            ResponseEntity<ApiResponse<Map<String, Object>>> statsResp = adminController.getWebhookStats(auth);
            assertEquals(HttpStatus.OK, statsResp.getStatusCode());
            assertEquals(2L, statsResp.getBody().getData().get("totalReceivedCount"));
            assertEquals(1L, statsResp.getBody().getData().get("totalProcessedCount"));
            assertEquals(1L, statsResp.getBody().getData().get("deadLetterCount"));
        }

        @Test
        @DisplayName("5.2 Non-admin user access is strictly denied with 403 Forbidden")
        void testNonAdminAccessDenied() {
            Authentication userAuth = mock(Authentication.class);
            doThrow(new AccessDeniedException("Requires SUPER_ADMIN role"))
                    .when(billingOwnershipGuard).assertSuperAdmin(userAuth);

            assertThrows(AccessDeniedException.class, () -> adminController.getWebhookStats(userAuth));
            assertThrows(AccessDeniedException.class, () -> adminController.listWebhookEvents(0, 20, null, null, userAuth));
            assertThrows(AccessDeniedException.class, () -> adminController.retryWebhookEvent(1L, userAuth));
        }
    }
}

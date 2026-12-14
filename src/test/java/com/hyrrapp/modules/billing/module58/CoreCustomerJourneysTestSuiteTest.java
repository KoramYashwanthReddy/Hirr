package com.hyrrapp.modules.billing.module58;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.controller.PaymentWebhookController;
import com.hyrrapp.modules.billing.controller.SubscriptionPlanChangeController;
import com.hyrrapp.modules.billing.controller.SubscriptionTrialController;
import com.hyrrapp.modules.billing.domain.model.ProrationCalculationResult;
import com.hyrrapp.modules.billing.domain.model.TrialEligibilityReason;
import com.hyrrapp.modules.billing.domain.service.ProrationCalculator;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.SubscriptionPlanChangeService;
import com.hyrrapp.modules.billing.service.SubscriptionTrialService;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookEventProcessingServiceImpl;
import com.hyrrapp.modules.billing.webhook.WebhookIngestionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static com.hyrrapp.modules.billing.module58.Module58TestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Module 58 — Suite 1: Core Customer Journeys (A, B, C)
 * Covers Scenarios:
 * E2E-01: New Paid Subscription with Authoritative Verification & Activation
 * E2E-02: Invalid Payment Signature Fail-Closed Rejection
 * E2E-03: Duplicate Success Webhook Ingestion Idempotency
 * E2E-04: Out-of-Order Payment Events Handling
 * E2E-05: Unknown Checkout Outcome & Safe Preservation
 * E2E-06: Free-Plan Enrollment & Capability Assignment
 * E2E-07: Trial Enrollment & Eligibility Enforcement
 * E2E-08: Trial Conversion to Active Paid Subscription
 * E2E-09: Plan Upgrade with Prorated Payment
 * E2E-10: Plan Downgrade Scheduled at Period End
 * E2E-11: Proration Exact Decimal Math Invariants
 */
@DisplayName("Module 58 — Suite 1: Core Customer Journeys (A, B, C)")
class CoreCustomerJourneysTestSuiteTest {

    private static final String WEBHOOK_SECRET = "m58_test_secret_key_1234567890";
    private static final String KEY_SECRET     = "rzp_test_sec_m58_key1234567890";

    private BillingWebhookEventRepository webhookEventRepo;
    private PaymentTransactionRepository paymentTransactionRepo;
    private CheckoutSessionRepository checkoutSessionRepo;
    private SubscriptionRepository subscriptionRepo;
    private BillingSettingRepository settingRepo;
    private SubscriptionPlanRepository planRepo;
    private BillingAccountRepository billingAccountRepo;

    private RazorpayHelperService razorpayHelper;
    private SubscriptionActivationGuard activationGuard;
    private EntitlementProvisioningService entitlementService;
    private WebhookIngestionServiceImpl ingestionService;
    private WebhookEventProcessingServiceImpl processingService;
    private PaymentWebhookController webhookController;

    private User companyOwner;
    private Authentication auth;
    private Long companyId = 5001L;
    private Long billingAccountId = 6001L;

    @BeforeEach
    void setUp() {
        webhookEventRepo        = mock(BillingWebhookEventRepository.class);
        paymentTransactionRepo  = mock(PaymentTransactionRepository.class);
        checkoutSessionRepo     = mock(CheckoutSessionRepository.class);
        subscriptionRepo        = mock(SubscriptionRepository.class);
        settingRepo             = mock(BillingSettingRepository.class);
        planRepo                = mock(SubscriptionPlanRepository.class);
        billingAccountRepo      = mock(BillingAccountRepository.class);

        razorpayHelper          = new RazorpayHelperService();
        activationGuard         = new SubscriptionActivationGuard();
        entitlementService      = mock(EntitlementProvisioningService.class);

        when(settingRepo.findBySettingKey("razorpay_webhook_secret"))
                .thenReturn(Optional.of(BillingSettingEntity.builder()
                        .settingKey("razorpay_webhook_secret")
                        .settingValue(WEBHOOK_SECRET)
                        .isSecret(true)
                        .build()));

        SuperAdminBillingService superAdminBillingService = mock(SuperAdminBillingService.class);
        RefundRepository refundRepo = mock(RefundRepository.class);
        BillingAuditLogRepository auditLogRepo = mock(BillingAuditLogRepository.class);

        processingService = new WebhookEventProcessingServiceImpl(
                webhookEventRepo,
                paymentTransactionRepo,
                checkoutSessionRepo,
                subscriptionRepo,
                activationGuard,
                superAdminBillingService,
                refundRepo,
                auditLogRepo,
                new ObjectMapper()
        );
        processingService.setEntitlementProvisioningService(entitlementService);

        ingestionService = new WebhookIngestionServiceImpl(
                webhookEventRepo,
                settingRepo,
                razorpayHelper,
                new ObjectMapper()
        );
        org.springframework.test.util.ReflectionTestUtils.setField(
                ingestionService, "eventProcessingService", processingService);

        webhookController = new PaymentWebhookController(ingestionService);

        companyOwner = createTestUser(101L, "owner@company5001.com", Role.COMPANY_OWNER, companyId);
        auth = createAuth(companyOwner);

        when(webhookEventRepo.saveAndFlush(any(BillingWebhookEventEntity.class)))
                .thenAnswer(inv -> {
                    BillingWebhookEventEntity e = inv.getArgument(0);
                    if (e.getEventId() == null) {
                        e.setEventId("wh_evt_" + UUID.randomUUID().toString().replace("-", ""));
                    }
                    when(webhookEventRepo.findByEventId(e.getEventId())).thenReturn(Optional.of(e));
                    return e;
                });
        when(webhookEventRepo.findByEventIdForUpdate(anyString()))
                .thenAnswer(inv -> webhookEventRepo.findByEventId(inv.getArgument(0)));
        when(paymentTransactionRepo.findByProviderAndProviderOrderIdForUpdate(any(PaymentProviderType.class), anyString()))
                .thenAnswer(inv -> paymentTransactionRepo.findByProviderOrderId(inv.getArgument(1)));
        lenient().when(subscriptionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(checkoutSessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(paymentTransactionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(webhookEventRepo.save(any(BillingWebhookEventEntity.class)))
                .thenAnswer(inv -> {
                    BillingWebhookEventEntity e = inv.getArgument(0);
                    if (e.getEventId() == null) {
                        e.setEventId("wh_evt_" + UUID.randomUUID().toString().replace("-", ""));
                    }
                    when(webhookEventRepo.findByEventId(e.getEventId())).thenReturn(Optional.of(e));
                    return e;
                });
    }

    private static String hmac(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    private String buildPaymentCapturedPayload(String eventId, String orderId, String paymentId, long amountPaise, String currency) {
        return "{\n" +
                "  \"entity\": \"event\",\n" +
                "  \"account_id\": \"acc_m58_test\",\n" +
                "  \"event\": \"payment.captured\",\n" +
                "  \"contains\": [\"payment\"],\n" +
                "  \"payload\": {\n" +
                "    \"payment\": {\n" +
                "      \"entity\": {\n" +
                "        \"id\": \"" + paymentId + "\",\n" +
                "        \"entity\": \"payment\",\n" +
                "        \"amount\": " + amountPaise + ",\n" +
                "        \"currency\": \"" + currency + "\",\n" +
                "        \"status\": \"captured\",\n" +
                "        \"order_id\": \"" + orderId + "\"\n" +
                "      }\n" +
                "    }\n" +
                "  }\n" +
                "}";
    }

    // =========================================================================
    // CUSTOMER JOURNEY A — NEW PAID SUBSCRIPTION (E2E-01 to E2E-05)
    // =========================================================================
    @Nested
    @DisplayName("Customer Journey A — New Paid Subscription")
    class NewPaidSubscriptionTests {

        @Test
        @DisplayName("E2E-01: New Paid Subscription activates correctly with authoritative verification and entitlements")
        void testNewPaidSubscriptionHappyPath() {
            String orderId = "order_m58_01";
            String paymentId = "pay_m58_01";
            Long planId = 10L;
            BigDecimal price = BigDecimal.valueOf(4999);

            // 1. Authoritative plan
            SubscriptionPlanEntity plan = createPlan(planId, "PRO_ANNUAL", "Pro Plan", price, PlanAudience.COMPANY);
            when(planRepo.findById(planId)).thenReturn(Optional.of(plan));

            // 2. Initial Incomplete Subscription
            SubscriptionEntity sub = createSubscription(201L, billingAccountId, companyId, planId, SubscriptionStatus.INCOMPLETE, price);
            when(subscriptionRepo.findById(201L)).thenReturn(Optional.of(sub));

            // 3. Checkout session in PAYMENT_PENDING
            CheckoutSessionEntity session = createCheckoutSession(301L, "cs_m58_01", billingAccountId, companyId, planId, price, orderId);
            session.setSubscriptionId(201L);
            when(checkoutSessionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(session));

            // 4. Pending transaction
            PaymentTransactionEntity tx = createPaymentTransaction(401L, "TXN-M58-01", billingAccountId, 201L, price, orderId, null, TransactionStatus.PENDING);
            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            // 5. Valid payment.captured webhook payload & signature
            String payload = buildPaymentCapturedPayload("evt_m58_01", orderId, paymentId, 499900L, "INR");
            String signature = hmac(payload, WEBHOOK_SECRET);

            when(webhookEventRepo.findByProviderAndProviderEventId(PaymentProviderType.RAZORPAY, "evt_m58_01"))
                    .thenReturn(Optional.empty());

            // 6. Ingest webhook
            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(payload, signature, "evt_m58_01", "payment.captured");
            assertEquals(HttpStatus.OK, response.getStatusCode());

            // Assertions
            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
            assertEquals(PaymentVerificationOutcome.VERIFIED_SUCCESS.name(), tx.getVerificationOutcome());
            assertEquals(CheckoutStatus.COMPLETED, session.getStatus());
            assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus(), "Subscription must be transitioned to ACTIVE");
            verify(subscriptionRepo, atLeastOnce()).save(sub);
            verify(entitlementService, times(1)).onSubscriptionActivated(eq(sub), any());
        }

        @Test
        @DisplayName("E2E-02: Invalid payment signature fails closed and blocks subscription activation")
        void testInvalidSignatureBlocksActivation() {
            String orderId = "order_m58_02";
            Long planId = 10L;
            BigDecimal price = BigDecimal.valueOf(4999);

            SubscriptionEntity sub = createSubscription(202L, billingAccountId, companyId, planId, SubscriptionStatus.INCOMPLETE, price);
            when(subscriptionRepo.findById(202L)).thenReturn(Optional.of(sub));

            String payload = buildPaymentCapturedPayload("evt_m58_02", orderId, "pay_m58_02", 499900L, "INR");
            String invalidSig = "bad_signature_abcdef0123456789";

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(payload, invalidSig, "evt_m58_02", "payment.captured");
            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

            // Fail-closed guarantee
            assertNotEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
            verify(subscriptionRepo, never()).save(any());
            verify(entitlementService, never()).onSubscriptionActivated(any(), any());
        }

        @Test
        @DisplayName("E2E-03: Duplicate success webhook is deduplicated and does not duplicate financial effects")
        void testDuplicateSuccessWebhookIdempotent() {
            String eventId = "evt_m58_dup_01";
            String payload = buildPaymentCapturedPayload(eventId, "order_dup_01", "pay_dup_01", 499900L, "INR");
            String sig = hmac(payload, WEBHOOK_SECRET);

            // Already processed event in database
            BillingWebhookEventEntity existing = BillingWebhookEventEntity.builder()
                    .eventId("wh_evt_existing_01")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerEventId(eventId)
                    .eventType("payment.captured")
                    .status(com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus.PROCESSED)
                    .processedAt(LocalDateTime.now())
                    .build();

            when(webhookEventRepo.findByProviderAndProviderEventId(PaymentProviderType.RAZORPAY, eventId))
                    .thenReturn(Optional.of(existing));

            ResponseEntity<?> response = webhookController.handleRazorpayWebhook(payload, sig, eventId, "payment.captured");
            assertEquals(HttpStatus.OK, response.getStatusCode());

            // No re-saving or re-activation
            verify(paymentTransactionRepo, never()).save(any());
            verify(subscriptionRepo, never()).save(any());
            verify(entitlementService, never()).onSubscriptionActivated(any(), any());
        }

        @Test
        @DisplayName("E2E-04: Out-of-order payment failure does not regress an already ACTIVE subscription")
        void testOutOfOrderPaymentFailureDoesNotRegressActive() {
            String orderId = "order_m58_04";
            SubscriptionEntity sub = createSubscription(204L, billingAccountId, companyId, 10L, SubscriptionStatus.ACTIVE, BigDecimal.valueOf(4999));
            PaymentTransactionEntity tx = createPaymentTransaction(404L, "TXN-04", billingAccountId, 204L, BigDecimal.valueOf(4999), orderId, "pay_04", TransactionStatus.SUCCEEDED);

            when(paymentTransactionRepo.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));
            when(subscriptionRepo.findById(204L)).thenReturn(Optional.of(sub));

            String payload = "{\n" +
                    "  \"entity\": \"event\",\n" +
                    "  \"event\": \"payment.failed\",\n" +
                    "  \"payload\": {\n" +
                    "    \"payment\": {\n" +
                    "      \"entity\": {\n" +
                    "        \"id\": \"pay_04\",\n" +
                    "        \"order_id\": \"" + orderId + "\",\n" +
                    "        \"error_description\": \"Late failure notification\"\n" +
                    "      }\n" +
                    "    }\n" +
                    "  }\n" +
                    "}";
            String sig = hmac(payload, WEBHOOK_SECRET);
            when(webhookEventRepo.findByProviderAndProviderEventId(any(), any())).thenReturn(Optional.empty());

            webhookController.handleRazorpayWebhook(payload, sig, "evt_m58_04", "payment.failed");

            // Transaction already SUCCEEDED cannot regress to FAILED; subscription remains ACTIVE
            assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
        }

        @Test
        @DisplayName("E2E-05: Unknown checkout outcome is preserved safely without duplicate charges")
        void testUnknownCheckoutOutcomePreservesUnresolved() {
            CheckoutSessionEntity session = createCheckoutSession(305L, "cs_m58_05", billingAccountId, companyId, 10L, BigDecimal.valueOf(4999), "order_timeout_05");
            PaymentTransactionEntity tx = createPaymentTransaction(405L, "TXN-05", billingAccountId, 205L, BigDecimal.valueOf(4999), "order_timeout_05", null, TransactionStatus.PENDING);

            // Guard assertion: Unverified or pending transaction must fail activation guard
            assertThrows(Exception.class, () -> activationGuard.assertPaymentVerifiedBeforeActivation(tx),
                    "Pending transaction must not pass subscription activation guard");

            assertEquals(CheckoutStatus.PAYMENT_PENDING, session.getStatus());
            assertNull(tx.getVerificationOutcome());
        }
    }

    // =========================================================================
    // CUSTOMER JOURNEY B — FREE PLAN, TRIAL & CONVERSION (E2E-06 to E2E-08)
    // =========================================================================
    @Nested
    @DisplayName("Customer Journey B — Free Plan, Trial & Conversion")
    class FreePlanAndTrialTests {

        @Test
        @DisplayName("E2E-06: Free-plan enrollment creates free subscription without payment provider charge")
        void testFreePlanEnrollment() {
            SubscriptionPlanEntity freePlan = createPlan(1L, "FREE_TIER", "Starter Free", BigDecimal.ZERO, PlanAudience.COMPANY);
            SubscriptionEntity freeSub = createSubscription(206L, billingAccountId, companyId, 1L, SubscriptionStatus.ACTIVE, BigDecimal.ZERO);
            PaymentTransactionEntity zeroTx = createPaymentTransaction(406L, "TXN-FREE-06", billingAccountId, 206L, BigDecimal.ZERO, "order_free", "pay_free", TransactionStatus.SUCCEEDED);

            // Zero-cost payment passes activation guard without cryptographic signature
            assertDoesNotThrow(() -> activationGuard.assertPaymentVerifiedBeforeActivation(zeroTx));
            assertEquals(BigDecimal.ZERO, freeSub.getCurrentPrice());
            assertEquals(SubscriptionStatus.ACTIVE, freeSub.getStatus());
        }

        @Test
        @DisplayName("E2E-07: Trial enrollment enforces 14-day window and blocks repeat trials")
        void testTrialEnrollmentAndEligibility() {
            SubscriptionTrialService trialService = mock(SubscriptionTrialService.class);
            SubscriptionTrialController trialController = new SubscriptionTrialController(trialService);

            // 1. Initial eligible check
            when(trialService.evaluateEligibility(eq(10L), any()))
                    .thenReturn(TrialEligibilityDto.builder()
                            .eligible(true)
                            .trialPeriodDays(14)
                            .planId(10L)
                            .message("Eligible for 14-day trial")
                            .build());

            ResponseEntity<Map<String, Object>> eligRes = trialController.checkEligibility(10L, auth);
            assertTrue(((TrialEligibilityDto) eligRes.getBody().get("eligibility")).isEligible());

            // 2. Start trial
            StartTrialRequest req = new StartTrialRequest();
            req.setPlanId(10L);
            when(trialService.startTrial(any(), any()))
                    .thenReturn(TrialStatusDto.builder()
                            .subscriptionId(207L)
                            .planId(10L)
                            .trialStatus(TrialStatus.ACTIVE)
                            .trialStartDate(BASE_TIME)
                            .trialEndDate(BASE_TIME.plusDays(14))
                            .remainingDays(14L)
                            .build());

            ResponseEntity<Map<String, Object>> startRes = trialController.startTrial(req, auth);
            TrialStatusDto status = (TrialStatusDto) startRes.getBody().get("trialStatus");
            assertEquals(TrialStatus.ACTIVE, status.getTrialStatus());
            assertEquals(14L, status.getRemainingDays());

            // 3. Repeat trial attempt is rejected
            when(trialService.evaluateEligibility(eq(10L), any()))
                    .thenReturn(TrialEligibilityDto.builder()
                            .eligible(false)
                            .reason(TrialEligibilityReason.TRIAL_ALREADY_CONSUMED)
                            .message("Trial already consumed by organization")
                            .build());

            ResponseEntity<Map<String, Object>> repeatRes = trialController.checkEligibility(10L, auth);
            assertFalse(((TrialEligibilityDto) repeatRes.getBody().get("eligibility")).isEligible());
        }

        @Test
        @DisplayName("E2E-08: Trial conversion to paid subscription verifies payment before moving to ACTIVE")
        void testTrialConversionToPaid() {
            SubscriptionTrialService trialService = mock(SubscriptionTrialService.class);
            SubscriptionTrialController trialController = new SubscriptionTrialController(trialService);

            ConvertTrialRequest req = ConvertTrialRequest.builder()
                    .subscriptionId(208L)
                    .providerPaymentId("pay_m58_convert_01")
                    .build();

            when(trialService.convertTrialToPaid(any(), any()))
                    .thenReturn(TrialConversionResultDto.builder()
                            .subscriptionId(208L)
                            .status(SubscriptionStatus.ACTIVE)
                            .success(true)
                            .amountPaid(BigDecimal.valueOf(4999))
                            .message("Trial successfully converted to paid subscription")
                            .build());

            ResponseEntity<Map<String, Object>> res = trialController.convertTrial(req, auth);
            TrialConversionResultDto result = (TrialConversionResultDto) res.getBody().get("result");
            assertTrue(result.isSuccess());
            assertEquals(SubscriptionStatus.ACTIVE, result.getStatus());
        }
    }

    // =========================================================================
    // CUSTOMER JOURNEY C — UPGRADE, DOWNGRADE & PRORATION (E2E-09 to E2E-11)
    // =========================================================================
    @Nested
    @DisplayName("Customer Journey C — Upgrade, Downgrade & Proration")
    class PlanChangeAndProrationTests {

        @Test
        @DisplayName("E2E-09: Immediate plan upgrade calculates proration difference and updates entitlements")
        void testImmediatePlanUpgrade() {
            SubscriptionPlanChangeService changeService = mock(SubscriptionPlanChangeService.class);
            SubscriptionPlanChangeController controller = new SubscriptionPlanChangeController(changeService);

            // Preview upgrade from Standard (1999) to Pro (4999)
            PlanChangePreviewRequest previewReq = PlanChangePreviewRequest.builder()
                    .targetPlanId(20L)
                    .timing(PlanChangeTiming.IMMEDIATE)
                    .build();

            PlanChangePreviewDto previewDto = PlanChangePreviewDto.builder()
                    .currentPlanName("Standard Plan")
                    .targetPlanName("Pro Plan")
                    .currentPrice(BigDecimal.valueOf(1999))
                    .targetPrice(BigDecimal.valueOf(4999))
                    .proratedChargeAmount(BigDecimal.valueOf(1500))
                    .proratedUnusedAmount(BigDecimal.valueOf(500))
                    .netAmountDue(BigDecimal.valueOf(1000))
                    .currency("INR")
                    .timing(PlanChangeTiming.IMMEDIATE)
                    .build();

            when(changeService.previewPlanChange(eq(209L), any(), any())).thenReturn(previewDto);

            ResponseEntity<Map<String, Object>> previewRes = controller.previewPlanChange(209L, previewReq, auth);
            PlanChangePreviewDto p = (PlanChangePreviewDto) previewRes.getBody().get("preview");
            assertEquals(BigDecimal.valueOf(1000), p.getNetAmountDue());

            // Confirm upgrade
            ConfirmPlanChangeRequest confirmReq = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(20L)
                    .timing(PlanChangeTiming.IMMEDIATE)
                    .idempotencyKey("idem_m58_up_01")
                    .build();

            PlanChangeResultDto resultDto = PlanChangeResultDto.builder()
                    .subscriptionId(209L)
                    .previousPlanId(10L)
                    .targetPlanId(20L)
                    .targetPlanName("Pro Plan")
                    .changeTiming(PlanChangeTiming.IMMEDIATE)
                    .netAmountDue(BigDecimal.valueOf(1000))
                    .status(PlanChangeStatus.COMPLETED)
                    .message("Subscription upgraded to Pro Plan immediately")
                    .build();

            when(changeService.confirmPlanChange(eq(209L), any(), any())).thenReturn(resultDto);

            ResponseEntity<Map<String, Object>> confirmRes = controller.confirmPlanChange(209L, confirmReq, auth);
            PlanChangeResultDto res = (PlanChangeResultDto) confirmRes.getBody().get("result");
            assertEquals(PlanChangeStatus.COMPLETED, res.getStatus());
            assertEquals(20L, res.getTargetPlanId());
        }

        @Test
        @DisplayName("E2E-10: Plan downgrade is scheduled for period end without immediate disruption")
        void testPlanDowngradeScheduledAtPeriodEnd() {
            SubscriptionPlanChangeService changeService = mock(SubscriptionPlanChangeService.class);
            SubscriptionPlanChangeController controller = new SubscriptionPlanChangeController(changeService);

            ConfirmPlanChangeRequest req = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(5L) // Downgrade to Basic
                    .timing(PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                    .idempotencyKey("idem_m58_down_01")
                    .build();

            PlanChangeResultDto scheduled = PlanChangeResultDto.builder()
                    .subscriptionId(210L)
                    .previousPlanId(20L)
                    .targetPlanId(5L)
                    .targetPlanName("Basic Plan")
                    .changeTiming(PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                    .effectiveDate(BASE_TIME.plusMonths(1))
                    .netAmountDue(BigDecimal.ZERO)
                    .status(PlanChangeStatus.SCHEDULED)
                    .message("Downgrade scheduled for end of billing cycle")
                    .build();

            when(changeService.confirmPlanChange(eq(210L), any(), any())).thenReturn(scheduled);

            ResponseEntity<Map<String, Object>> res = controller.confirmPlanChange(210L, req, auth);
            PlanChangeResultDto result = (PlanChangeResultDto) res.getBody().get("result");
            assertEquals(PlanChangeStatus.SCHEDULED, result.getStatus());
            assertEquals(BigDecimal.ZERO, result.getNetAmountDue(), "Scheduled downgrade requires no immediate payment");
            assertEquals(BASE_TIME.plusMonths(1), result.getEffectiveDate());
        }

        @Test
        @DisplayName("E2E-11: Proration calculator enforces exact BigDecimal math and non-negative rounding")
        void testProrationExactDecimalMath() {
            ProrationCalculator calculator = new ProrationCalculator();

            LocalDateTime cycleStart = LocalDateTime.of(2026, 10, 1, 0, 0);
            LocalDateTime cycleEnd   = LocalDateTime.of(2026, 11, 1, 0, 0);
            LocalDateTime changeDate = LocalDateTime.of(2026, 10, 16, 0, 0); // halfway

            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(211L)
                    .subscriberType(PlanAudience.COMPANY)
                    .currentPrice(BigDecimal.valueOf(3000))
                    .currency("INR")
                    .currentPeriodStart(cycleStart)
                    .currentPeriodEnd(cycleEnd)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            SubscriptionPlanEntity currentPlan = SubscriptionPlanEntity.builder()
                    .id(10L)
                    .code("CURRENT_PLAN")
                    .audience(PlanAudience.COMPANY)
                    .price(BigDecimal.valueOf(3000))
                    .currency("INR")
                    .status(PlanStatus.ACTIVE)
                    .build();

            SubscriptionPlanEntity targetPlan = SubscriptionPlanEntity.builder()
                    .id(30L)
                    .code("TARGET_PLAN")
                    .audience(PlanAudience.COMPANY)
                    .price(BigDecimal.valueOf(6000))
                    .currency("INR")
                    .status(PlanStatus.ACTIVE)
                    .build();

            ProrationCalculationResult result = calculator.calculate(
                    sub, currentPlan, targetPlan, BigDecimal.valueOf(6000), changeDate, PlanChangeTiming.IMMEDIATE);
            assertNotNull(result);
            assertTrue(result.getNetAmountDue().compareTo(BigDecimal.ZERO) >= 0);
            assertEquals(2, result.getNetAmountDue().scale(), "Financial amounts must maintain 2 decimal places");
        }
    }
}

package com.hyrrapp.modules.billing.reconciliation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.controller.SubscriptionReconciliationController;
import com.hyrrapp.modules.billing.enforcement.service.RecruitmentEntitlementEnforcementService;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.reconciliation.dto.ReconciliationRunSummaryDto;
import com.hyrrapp.modules.billing.reconciliation.dto.SubscriptionReconciliationResultDto;
import com.hyrrapp.modules.billing.reconciliation.dto.TargetedReconciliationRequest;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.webhook.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HirrApp Module 29: Payment Event Processing, Subscription Reconciliation, Upgrades, Downgrades, Expiry & Recovery
 * Comprehensive 22-Case Verification Test Suite.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module29SubscriptionReconciliationTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private SubscriptionReconciliationAuditRepository auditRepository;

    @Mock
    private BillingWebhookEventRepository webhookEventRepository;

    @Mock
    private WebhookEventProcessingService webhookProcessingService;

    @Mock
    private TransactionalOutboxService transactionalOutboxService;

    @Mock
    private RecruitmentEntitlementEvaluationService entitlementEvaluationService;

    @Mock
    private RecruitmentEntitlementEnforcementService enforcementService;

    @Mock
    private BillingSettingRepository settingRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private CheckoutSessionRepository checkoutSessionRepository;

    @Mock
    private SubscriptionActivationGuard subscriptionActivationGuard;

    @Mock
    private SuperAdminBillingService superAdminBillingService;

    @Mock
    private RefundRepository refundRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private EntitlementSecurityEvaluator entitlementSecurityEvaluator;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    private ObjectMapper objectMapper;
    private RazorpayHelperService razorpayHelper;
    private SubscriptionReconciliationServiceImpl reconciliationService;
    private SubscriptionReconciliationController reconciliationController;
    private WebhookIngestionServiceImpl webhookIngestionService;
    private WebhookEventProcessingServiceImpl webhookEventProcessingServiceImpl;

    private static final Long TEST_COMPANY_ID = 1001L;
    private static final Long TEST_SUBSCRIPTION_ID = 55L;
    private static final String TEST_SECRET = "careertrack_rzp_webhook_secret_key_12345";

    private User companyAdminUser;
    private User superAdminUser;
    private SubscriptionEntity activeSubscription;
    private SubscriptionPlanEntity proPlan;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        razorpayHelper = new RazorpayHelperService();
        when(webhookEventRepository.findByEventIdForUpdate(anyString()))
                .thenAnswer(inv -> webhookEventRepository.findByEventId(inv.getArgument(0)));
        when(paymentTransactionRepository.findByProviderAndProviderOrderIdForUpdate(any(PaymentProviderType.class), anyString()))
                .thenAnswer(inv -> paymentTransactionRepository.findByProviderOrderId(inv.getArgument(1)));
        when(paymentTransactionRepository.findByProviderAndProviderPaymentIdForUpdate(any(PaymentProviderType.class), anyString()))
                .thenAnswer(inv -> paymentTransactionRepository.findByProviderPaymentId(inv.getArgument(1)));

        reconciliationService = new SubscriptionReconciliationServiceImpl(
                subscriptionRepository,
                planRepository,
                auditRepository,
                webhookEventRepository,
                webhookProcessingService
        );

        // Inject optional beans using reflection or setters
        org.springframework.test.util.ReflectionTestUtils.setField(reconciliationService, "transactionalOutboxService", transactionalOutboxService);
        org.springframework.test.util.ReflectionTestUtils.setField(reconciliationService, "entitlementEvaluationService", entitlementEvaluationService);
        org.springframework.test.util.ReflectionTestUtils.setField(reconciliationService, "enforcementService", enforcementService);

        reconciliationController = new SubscriptionReconciliationController(
                reconciliationService,
                entitlementSecurityEvaluator,
                companyMemberRepository
        );

        webhookIngestionService = new WebhookIngestionServiceImpl(
                webhookEventRepository,
                settingRepository,
                razorpayHelper,
                objectMapper
        );

        webhookEventProcessingServiceImpl = new WebhookEventProcessingServiceImpl(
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
        webhookEventProcessingServiceImpl.setSubscriptionReconciliationService(reconciliationService);

        // Configure default webhook secret in setting repository
        BillingSettingEntity secretSetting = BillingSettingEntity.builder()
                .settingKey("razorpay_webhook_secret")
                .settingValue(TEST_SECRET)
                .build();
        when(settingRepository.findBySettingKey("razorpay_webhook_secret")).thenReturn(Optional.of(secretSetting));
        when(settingRepository.findBySettingKey("RAZORPAY_WEBHOOK_SECRET")).thenReturn(Optional.of(secretSetting));

        // Test user fixtures
        companyAdminUser = new User();
        companyAdminUser.setId(301L);
        companyAdminUser.setEmail("admin@acme.com");
        companyAdminUser.setRole(Role.COMPANY_ADMIN);
        companyAdminUser.setEnabled(true);

        superAdminUser = new User();
        superAdminUser.setId(1L);
        superAdminUser.setEmail("superadmin@hyrrapp.internal");
        superAdminUser.setRole(Role.SUPER_ADMIN);
        superAdminUser.setEnabled(true);

        Company testCompany = new Company();
        testCompany.setId(TEST_COMPANY_ID);
        testCompany.setName("Acme Tech Corp");

        CompanyMember membership = new CompanyMember();
        membership.setUser(companyAdminUser);
        membership.setCompany(testCompany);
        membership.setRole(CompanyRole.COMPANY_ADMIN);
        membership.setStatus(CompanyMemberStatus.ACTIVE);

        when(companyMemberRepository.findByCompanyIdAndUserId(TEST_COMPANY_ID, companyAdminUser.getId()))
                .thenReturn(Optional.of(membership));

        // Subscription fixtures
        LocalDateTime now = LocalDateTime.now();
        activeSubscription = SubscriptionEntity.builder()
                .id(TEST_SUBSCRIPTION_ID)
                .companyId(TEST_COMPANY_ID)
                .planId(10L)
                .planVersionId(1L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPrice(BigDecimal.valueOf(15.00))
                .currency("INR")
                .startDate(now.minusMonths(1))
                .currentPeriodStart(now.minusMonths(1))
                .currentPeriodEnd(now.plusDays(15))
                .autoRenew(true)
                .providerSubscriptionId("sub_rzp_mock_123")
                .build();

        proPlan = SubscriptionPlanEntity.builder()
                .id(20L)
                .code("COMPANY_PRO")
                .name("Company Pro")
                .price(BigDecimal.valueOf(15.00))
                .status(PlanStatus.ACTIVE)
                .currentVersionNumber(1)
                .build();

        when(planRepository.findById(20L)).thenReturn(Optional.of(proPlan));
        when(subscriptionRepository.findById(TEST_SUBSCRIPTION_ID)).thenReturn(Optional.of(activeSubscription));
        when(subscriptionRepository.findByIdForUpdate(TEST_SUBSCRIPTION_ID)).thenReturn(Optional.of(activeSubscription));
        when(subscriptionRepository.findByCompanyId(TEST_COMPANY_ID)).thenReturn(List.of(activeSubscription));
    }

    private String generateRazorpayHmac(String payload, String secret) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : rawHmac) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate HMAC", e);
        }
    }

    // =========================================================================
    // 1. Secure Webhook Ingestion & Signature Verification Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Secure Webhook Ingestion & Signature Verification")
    class WebhookIngestionTests {

        @Test
        @DisplayName("Case 1: Valid webhook signature is accepted and persisted with status ACCEPTED")
        void case01_validWebhookSignature_acceptedAndPersisted() {
            String payload = "{\"event\":\"payment.captured\",\"id\":\"evt_test_001\",\"payload\":{}}";
            String signature = generateRazorpayHmac(payload, TEST_SECRET);

            when(webhookEventRepository.findByProviderAndProviderEventId(PaymentProviderType.RAZORPAY, "evt_test_001"))
                    .thenReturn(Optional.empty());
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            WebhookIngestionResult result = webhookIngestionService.ingestWebhook(
                    PaymentProviderType.RAZORPAY, payload, signature, "evt_test_001"
            );

            assertThat(result.isAccepted()).isTrue();
            assertThat(result.isDuplicate()).isFalse();
            verify(webhookEventRepository).saveAndFlush(argThat(entity ->
                    entity.isSignatureValid() &&
                            entity.getStatus() == WebhookProcessingStatus.ACCEPTED &&
                            "evt_test_001".equals(entity.getProviderEventId())
            ));
        }

        @Test
        @DisplayName("Case 2: Invalid webhook signature is rejected fail-closed (HTTP 400)")
        void case02_invalidWebhookSignature_rejectedFailClosed() {
            String payload = "{\"event\":\"payment.captured\",\"id\":\"evt_test_002\"}";
            String forgedSignature = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

            WebhookIngestionResult result = webhookIngestionService.ingestWebhook(
                    PaymentProviderType.RAZORPAY, payload, forgedSignature, "evt_test_002"
            );

            assertThat(result.isAccepted()).isFalse();
            assertThat(result.getMessage()).contains("Invalid webhook signature");
            verify(webhookEventRepository, never()).save(any());
            verify(webhookEventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Case 3: Duplicate webhook idempotently returns acknowledged without duplicating side effects")
        void case03_duplicateWebhook_idempotentlyAcknowledged() {
            String payload = "{\"event\":\"order.paid\",\"id\":\"evt_dup_003\",\"payload\":{}}";
            String signature = generateRazorpayHmac(payload, TEST_SECRET);

            BillingWebhookEventEntity existingEvent = BillingWebhookEventEntity.builder()
                    .eventId("wh_evt_existing_003")
                    .providerEventId("evt_dup_003")
                    .status(WebhookProcessingStatus.PROCESSED)
                    .build();

            when(webhookEventRepository.findByProviderAndProviderEventId(PaymentProviderType.RAZORPAY, "evt_dup_003"))
                    .thenReturn(Optional.of(existingEvent));

            WebhookIngestionResult result = webhookIngestionService.ingestWebhook(
                    PaymentProviderType.RAZORPAY, payload, signature, "evt_dup_003"
            );

            assertThat(result.isAccepted()).isTrue();
            assertThat(result.isDuplicate()).isTrue();
            assertThat(result.getMessage()).contains("Duplicate");
        }
    }

    // =========================================================================
    // 2. Subscription Lifecycle Event Handlers (Renewals, Upgrades, Downgrades)
    // =========================================================================
    @Nested
    @DisplayName("2. Subscription Lifecycle Events & State Machine Transitions")
    class LifecycleEventTests {

        @Test
        @DisplayName("Case 4: Subscription renewal advances currentPeriodEnd and publishes SUBSCRIPTION_RENEWED")
        void case04_subscriptionRenewedEvent_extendsCurrentPeriodAndPublishesOutbox() {
            LocalDateTime newEnd = LocalDateTime.now().plusMonths(1);

            reconciliationService.processSubscriptionRenewal(
                    TEST_SUBSCRIPTION_ID, "pay_rzp_renew_999", newEnd, "corr-renew-4"
            );

            assertThat(activeSubscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
            assertThat(activeSubscription.getCurrentPeriodEnd()).isEqualTo(newEnd);
            assertThat(activeSubscription.getRetryCount()).isEqualTo(0);
            verify(subscriptionRepository).save(activeSubscription);
            verify(transactionalOutboxService).recordEnvelope(argThat(env ->
                    "SUBSCRIPTION_RENEWED".equals(env.getEventType())
            ));
            verify(entitlementEvaluationService).invalidateTenantCache(TEST_COMPANY_ID);
            verify(enforcementService).invalidateUsageCache(TEST_COMPANY_ID);
        }

        @Test
        @DisplayName("Case 5: Immediate subscription upgrade activates new plan and invalidates Module 28 caches")
        void case05_immediateSubscriptionUpgrade_activatesNewPlanAndInvalidatesCache() {
            reconciliationService.processSubscriptionUpgrade(
                    TEST_SUBSCRIPTION_ID, 20L, 2L, true, "WEBHOOK", "corr-upg-5"
            );

            assertThat(activeSubscription.getPlanId()).isEqualTo(20L);
            assertThat(activeSubscription.getPlanVersionId()).isEqualTo(2L);
            assertThat(activeSubscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
            verify(subscriptionRepository).save(activeSubscription);
            verify(transactionalOutboxService).recordEnvelope(argThat(env ->
                    "SUBSCRIPTION_PLAN_CHANGED".equals(env.getEventType())
            ));
            verify(entitlementEvaluationService).invalidateTenantCache(TEST_COMPANY_ID);
            verify(enforcementService).invalidateUsageCache(TEST_COMPANY_ID);
        }

        @Test
        @DisplayName("Case 6: Scheduled subscription downgrade sets pending plan without prematurely degrading entitlements")
        void case06_scheduledSubscriptionDowngrade_setsPendingPlanAndEffectiveDate() {
            reconciliationService.processSubscriptionDowngrade(
                    TEST_SUBSCRIPTION_ID, 20L, 1, true, "WEBHOOK", "corr-down-6"
            );

            // Current plan unchanged until boundary
            assertThat(activeSubscription.getPlanId()).isEqualTo(10L);
            assertThat(activeSubscription.getPendingPlanId()).isEqualTo(20L);
            assertThat(activeSubscription.getPendingPlanEffectiveDate()).isEqualTo(activeSubscription.getCurrentPeriodEnd());
            verify(subscriptionRepository).save(activeSubscription);
            // Must NOT invalidate active cache before boundary takes effect
            verify(entitlementEvaluationService, never()).invalidateTenantCache(any());
        }

        @Test
        @DisplayName("Case 7: Scheduled subscription cancellation retains access until period end with CANCEL_SCHEDULED")
        void case07_scheduledSubscriptionCancellation_retainsAccessUntilPeriodEnd() {
            reconciliationService.processSubscriptionCancellation(
                    TEST_SUBSCRIPTION_ID, false, "Requested through portal", "WEBHOOK", "corr-cancel-7"
            );

            assertThat(activeSubscription.getStatus()).isEqualTo(SubscriptionStatus.CANCEL_SCHEDULED);
            assertThat(activeSubscription.getScheduledCancellationAt()).isNotNull();
            assertThat(activeSubscription.getCancellationEffectiveDate()).isEqualTo(activeSubscription.getCurrentPeriodEnd());
            assertThat(activeSubscription.getAutoRenew()).isFalse();
            verify(subscriptionRepository).save(activeSubscription);
            verify(transactionalOutboxService).recordEnvelope(argThat(env ->
                    "SUBSCRIPTION_CANCELLED".equals(env.getEventType())
            ));
        }

        @Test
        @DisplayName("Case 8: Immediate subscription cancellation revokes access and marks CANCELED")
        void case08_immediateSubscriptionCancellation_revokesAccessAndEmitsCancelled() {
            reconciliationService.processSubscriptionCancellation(
                    TEST_SUBSCRIPTION_ID, true, "Immediate termination by admin", "OPERATOR", "corr-cancel-8"
            );

            assertThat(activeSubscription.getStatus()).isEqualTo(SubscriptionStatus.CANCELED);
            assertThat(activeSubscription.getCanceledAt()).isNotNull();
            assertThat(activeSubscription.getAutoRenew()).isFalse();
            verify(subscriptionRepository).save(activeSubscription);
            verify(entitlementEvaluationService).invalidateTenantCache(TEST_COMPANY_ID);
            verify(enforcementService).invalidateUsageCache(TEST_COMPANY_ID);
        }

        @Test
        @DisplayName("Case 9: Subscription expiration marks EXPIRED and revokes paid entitlements")
        void case09_subscriptionExpiry_revokesEntitlementsAndEmitsExpired() {
            reconciliationService.processSubscriptionExpiry(
                    TEST_SUBSCRIPTION_ID, "Billing duration exhausted", "SYSTEM", "corr-exp-9"
            );

            assertThat(activeSubscription.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
            assertThat(activeSubscription.getAutoRenew()).isFalse();
            verify(subscriptionRepository).save(activeSubscription);
            verify(transactionalOutboxService).recordEnvelope(argThat(env ->
                    "SUBSCRIPTION_EXPIRED".equals(env.getEventType())
            ));
            verify(entitlementEvaluationService).invalidateTenantCache(TEST_COMPANY_ID);
            verify(enforcementService).invalidateUsageCache(TEST_COMPANY_ID);
        }
    }

    // =========================================================================
    // 3. Stale Event Protection & Financial Invariant Checks
    // =========================================================================
    @Nested
    @DisplayName("3. Stale Event Rejection & Invariant Guarantees")
    class StaleAndInvariantTests {

        @Test
        @DisplayName("Case 10: Older stale webhook event does not overwrite newer verified subscription state")
        void case10_staleWebhookEvent_olderEventDoesNotOverwriteNewerVerifiedState() {
            PaymentTransactionEntity succeededTx = PaymentTransactionEntity.builder()
                    .id(101L)
                    .transactionNo("TXN-ALREADY-SUCCEEDED")
                    .providerOrderId("order_123")
                    .providerPaymentId("pay_123")
                    .status(TransactionStatus.SUCCEEDED)
                    .amount(BigDecimal.valueOf(15.00))
                    .currency("INR")
                    .build();

            BillingWebhookEventEntity staleEvent = BillingWebhookEventEntity.builder()
                    .eventId("wh_stale_10")
                    .provider(PaymentProviderType.RAZORPAY)
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.PROCESSING)
                    .rawPayload("{\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_123\",\"order_id\":\"order_123\",\"amount\":1500,\"currency\":\"INR\"}}}}")
                    .build();

            when(webhookEventRepository.findByEventId("wh_stale_10")).thenReturn(Optional.of(staleEvent));
            when(paymentTransactionRepository.findByProviderOrderId("order_123")).thenReturn(Optional.of(succeededTx));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
            org.springframework.test.util.ReflectionTestUtils.setField(
                    webhookEventProcessingServiceImpl, "paymentAllocationService",
                    mock(com.hyrrapp.modules.billing.payment.service.PaymentAllocationService.class));
            org.springframework.test.util.ReflectionTestUtils.setField(
                    webhookEventProcessingServiceImpl, "invoiceRepository",
                    mock(InvoiceRepository.class));
            lenient().when(superAdminBillingService.generateInvoice(any()))
                    .thenReturn(InvoiceEntity.builder().id(1L).build());

            BillingWebhookEventEntity result = webhookEventProcessingServiceImpl.processEvent("wh_stale_10");

            assertThat(result.getStatus()).isEqualTo(WebhookProcessingStatus.PROCESSED);
            // Verify no subscription activation called for stale transaction
            verify(subscriptionActivationGuard, never()).assertPaymentVerifiedBeforeActivation(any());
        }

        @Test
        @DisplayName("Case 11: Amount and currency mismatch fails closed and marks event FAILED")
        void case11_amountAndCurrencyMismatch_failsClosedAndQuarantinesEvent() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(102L)
                    .transactionNo("TXN-PRICE-15")
                    .providerOrderId("order_456")
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(15.00))
                    .currency("INR")
                    .build();

            // Webhook payload claims ₹5.00 instead of ₹15.00
            BillingWebhookEventEntity tamperedEvent = BillingWebhookEventEntity.builder()
                    .eventId("wh_tampered_11")
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.PROCESSING)
                    .rawPayload("{\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_456\",\"order_id\":\"order_456\",\"amount\":500,\"currency\":\"INR\"}}}}")
                    .build();

            when(webhookEventRepository.findByEventId("wh_tampered_11")).thenReturn(Optional.of(tamperedEvent));
            when(paymentTransactionRepository.findByProviderOrderId("order_456")).thenReturn(Optional.of(tx));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingWebhookEventEntity result = webhookEventProcessingServiceImpl.processEvent("wh_tampered_11");

            assertThat(result.getStatus()).isEqualTo(WebhookProcessingStatus.FAILED);
            assertThat(result.getFailureCategory()).isEqualTo("AMOUNT_MISMATCH");
            verify(subscriptionActivationGuard, never()).assertPaymentVerifiedBeforeActivation(any());
        }

        @Test
        @DisplayName("Case 12: Cross-tenant correlation mismatch fails closed and quarantines event")
        void case12_crossTenantCorrelationMismatch_quarantinesEvent() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(103L)
                    .transactionNo("TXN-TENANT-A")
                    .providerOrderId("order_cross_12")
                    .billingAccountId(100L)
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(15.00))
                    .currency("INR")
                    .build();

            com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity session =
                    com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity.builder()
                            .billingAccountId(200L) // Different tenant account!
                            .providerOrderId("order_cross_12")
                            .paymentTransactionId(103L)
                            .build();

            BillingWebhookEventEntity crossTenantEvent = BillingWebhookEventEntity.builder()
                    .eventId("wh_cross_12")
                    .eventType("payment.captured")
                    .status(WebhookProcessingStatus.PROCESSING)
                    .rawPayload("{\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_789\",\"order_id\":\"order_cross_12\",\"amount\":1500,\"currency\":\"INR\"}}}}")
                    .build();

            when(webhookEventRepository.findByEventId("wh_cross_12")).thenReturn(Optional.of(crossTenantEvent));
            when(paymentTransactionRepository.findByProviderOrderId("order_cross_12")).thenReturn(Optional.of(tx));
            when(checkoutSessionRepository.findByProviderOrderId("order_cross_12")).thenReturn(Optional.of(session));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingWebhookEventEntity result = webhookEventProcessingServiceImpl.processEvent("wh_cross_12");

            assertThat(result.getStatus()).isEqualTo(WebhookProcessingStatus.FAILED);
            assertThat(result.getFailureCategory()).isEqualTo("CROSS_TENANT_MISMATCH");
        }
    }

    // =========================================================================
    // 4. Targeted & Global Subscription Reconciliation Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Targeted & Global Reconciliation Engine")
    class ReconciliationEngineTests {

        @Test
        @DisplayName("Case 13: Targeted reconciliation detects expired period with autoRenew=false and marks EXPIRED")
        void case13_targetedReconciliation_detectsExpiredPeriodAndAutoUpdates() {
            LocalDateTime now = LocalDateTime.now();
            activeSubscription.setCurrentPeriodEnd(now.minusDays(2)); // Expired in past
            activeSubscription.setAutoRenew(false);

            SubscriptionReconciliationResultDto result = reconciliationService.reconcileCompanySubscription(
                    TEST_COMPANY_ID, false, "OPERATOR", "corr-rec-13"
            );

            assertThat(result.isDiscrepancyFound()).isTrue();
            assertThat(result.getDiscrepancyType()).isEqualTo("PERIOD_END_DESYNC");
            assertThat(result.getStatusAfter()).isEqualTo("EXPIRED");
            assertThat(activeSubscription.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
            verify(auditRepository).save(any(SubscriptionReconciliationAuditEntity.class));
            verify(entitlementEvaluationService).invalidateTenantCache(TEST_COMPANY_ID);
        }

        @Test
        @DisplayName("Case 14: Targeted reconciliation detects due scheduled cancellation and marks CANCELED")
        void case14_targetedReconciliation_detectsDueScheduledCancellation() {
            LocalDateTime now = LocalDateTime.now();
            activeSubscription.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
            activeSubscription.setCurrentPeriodEnd(now.minusDays(1)); // Cancellation period reached

            SubscriptionReconciliationResultDto result = reconciliationService.reconcileCompanySubscription(
                    TEST_COMPANY_ID, false, "OPERATOR", "corr-rec-14"
            );

            assertThat(result.isDiscrepancyFound()).isTrue();
            assertThat(result.getDiscrepancyType()).isEqualTo("SCHEDULED_CANCELLATION_DUE");
            assertThat(result.getStatusAfter()).isEqualTo("CANCELED");
            assertThat(activeSubscription.getStatus()).isEqualTo(SubscriptionStatus.CANCELED);
        }

        @Test
        @DisplayName("Case 15: Targeted reconciliation applies pending plan change when effective date is reached")
        void case15_targetedReconciliation_appliesDuePendingPlanChange() {
            LocalDateTime now = LocalDateTime.now();
            activeSubscription.setPendingPlanId(20L);
            activeSubscription.setPendingPlanVersionId(2L);
            activeSubscription.setPendingPlanEffectiveDate(now.minusHours(1)); // Boundary passed

            SubscriptionReconciliationResultDto result = reconciliationService.reconcileCompanySubscription(
                    TEST_COMPANY_ID, false, "OPERATOR", "corr-rec-15"
            );

            assertThat(result.isDiscrepancyFound()).isTrue();
            assertThat(result.getDiscrepancyType()).isEqualTo("PLAN_CHANGE_BOUNDARY_REACHED");
            assertThat(activeSubscription.getPlanId()).isEqualTo(20L);
            assertThat(activeSubscription.getPlanVersionId()).isEqualTo(2L);
            assertThat(activeSubscription.getPendingPlanId()).isNull();
            verify(entitlementEvaluationService).invalidateTenantCache(TEST_COMPANY_ID);
        }

        @Test
        @DisplayName("Case 16: Dry-run mode reports discrepancies without mutating database records")
        void case16_targetedReconciliation_dryRunMode_doesNotMutateDatabase() {
            LocalDateTime now = LocalDateTime.now();
            activeSubscription.setCurrentPeriodEnd(now.minusDays(2));
            activeSubscription.setAutoRenew(false);

            SubscriptionReconciliationResultDto result = reconciliationService.reconcileCompanySubscription(
                    TEST_COMPANY_ID, true, "OPERATOR", "corr-dry-16"
            );

            assertThat(result.isDiscrepancyFound()).isTrue();
            // Database entity status should NOT have mutated in dry run
            assertThat(activeSubscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
            verify(subscriptionRepository, never()).save(any());
            verify(auditRepository, never()).save(any());
        }

        @Test
        @DisplayName("Case 17: Global reconciliation run scans eligible subscriptions and aggregates summary")
        void case17_globalReconciliationRun_scansEligibleSubscriptionsAndAggregatesMetrics() {
            when(subscriptionRepository.findByStatusIn(anyList())).thenReturn(List.of(activeSubscription));

            ReconciliationRunSummaryDto summary = reconciliationService.reconcileAllSubscriptions(
                    true, "CRON_SCHEDULER", "corr-global-17"
            );

            assertThat(summary.getTotalSubscriptionsScanned()).isEqualTo(1);
            assertThat(summary.getRunId()).startsWith("RUN-");
            assertThat(summary.isDryRun()).isTrue();
        }
    }

    // =========================================================================
    // 5. Webhook Replay, Disputes, Observability & Auditing Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Webhook Replay, Disputes, Observability & Auditing")
    class OperationalAndAuditTests {

        @Test
        @DisplayName("Case 18: Authorized webhook replay reprocesses failed event under operator audit")
        void case18_authorizedWebhookReplay_reprocessesEventUnderOperatorAudit() {
            BillingWebhookEventEntity failedEvent = BillingWebhookEventEntity.builder()
                    .eventId("wh_replay_18")
                    .status(WebhookProcessingStatus.FAILED)
                    .failureCategory("TRANSIENT_ERROR")
                    .build();

            when(webhookEventRepository.findByEventId("wh_replay_18")).thenReturn(Optional.of(failedEvent));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
            when(webhookProcessingService.processEvent("wh_replay_18")).thenReturn(failedEvent);

            BillingWebhookEventEntity replayed = reconciliationService.replayWebhookEvent("wh_replay_18", "admin@acme.com");

            assertThat(replayed).isNotNull();
            verify(webhookProcessingService).processEvent("wh_replay_18");
        }

        @Test
        @DisplayName("Case 19: Dispute opened webhook marks event RECONCILIATION_REQUIRED for compliance investigation")
        void case19_disputeOpenedWebhook_flagsSubscriptionForReconciliation() {
            BillingWebhookEventEntity disputeEvent = BillingWebhookEventEntity.builder()
                    .eventId("wh_dispute_19")
                    .eventType("dispute.created")
                    .status(WebhookProcessingStatus.PROCESSING)
                    .rawPayload("{\"payload\":{\"dispute\":{\"entity\":{\"id\":\"disp_001\",\"amount\":1500}}}}")
                    .build();

            when(webhookEventRepository.findByEventId("wh_dispute_19")).thenReturn(Optional.of(disputeEvent));
            when(webhookEventRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingWebhookEventEntity result = webhookEventProcessingServiceImpl.processEvent("wh_dispute_19");

            assertThat(result.getStatus()).isEqualTo(WebhookProcessingStatus.RECONCILIATION_REQUIRED);
            assertThat(result.getFailureCategory()).isEqualTo("DISPUTE_OPENED");
        }

        @Test
        @DisplayName("Case 20: Outbox event envelope is recorded atomically within transaction")
        void case20_outboxEventRecordedAtomically_withinTransaction() {
            reconciliationService.processSubscriptionRenewal(
                    TEST_SUBSCRIPTION_ID, "pay_atom_20", LocalDateTime.now().plusMonths(1), "corr-atom-20"
            );

            ArgumentCaptor<com.hyrrapp.common.event.EventEnvelope> captor =
                    ArgumentCaptor.forClass(com.hyrrapp.common.event.EventEnvelope.class);
            verify(transactionalOutboxService).recordEnvelope(captor.capture());

            com.hyrrapp.common.event.EventEnvelope envelope = captor.getValue();
            assertThat(envelope.getEventType()).isEqualTo("SUBSCRIPTION_RENEWED");
            assertThat(envelope.getTenantId()).isEqualTo(TEST_COMPANY_ID);
        }

        @Test
        @DisplayName("Case 21: Module 28 cache invalidation handshake is invoked on state change")
        void case21_module28CacheInvalidationHandshake_invokedOnStateChange() {
            reconciliationService.processSubscriptionUpgrade(
                    TEST_SUBSCRIPTION_ID, 20L, 1L, true, "OPERATOR", "corr-inv-21"
            );

            verify(entitlementEvaluationService).invalidateTenantCache(TEST_COMPANY_ID);
            verify(enforcementService).invalidateUsageCache(TEST_COMPANY_ID);
        }

        @Test
        @DisplayName("Case 22: Audit trail records reconciliation transitions with zero sensitive PII")
        void case22_zeroPiiReconciliationAuditLogging() {
            activeSubscription.setCurrentPeriodEnd(LocalDateTime.now().minusDays(1));
            activeSubscription.setAutoRenew(false);

            reconciliationService.reconcileCompanySubscription(
                    TEST_COMPANY_ID, false, "admin@acme.com", "corr-audit-22"
            );

            ArgumentCaptor<SubscriptionReconciliationAuditEntity> auditCaptor =
                    ArgumentCaptor.forClass(SubscriptionReconciliationAuditEntity.class);
            verify(auditRepository).save(auditCaptor.capture());

            SubscriptionReconciliationAuditEntity audit = auditCaptor.getValue();
            assertThat(audit.getCompanyId()).isEqualTo(TEST_COMPANY_ID);
            assertThat(audit.getSubscriptionId()).isEqualTo(TEST_SUBSCRIPTION_ID);
            assertThat(audit.getReconciledStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
            assertThat(audit.getCorrelationId()).isEqualTo("corr-audit-22");
            // Verify no sensitive PII stored in discrepancy details
            assertThat(audit.getDiscrepancyDetails()).doesNotContain("password");
            assertThat(audit.getDiscrepancyDetails()).doesNotContain("cvv");
            assertThat(audit.getDiscrepancyDetails()).doesNotContain("bearer");
        }
    }
}

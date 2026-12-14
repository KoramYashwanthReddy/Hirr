package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.checkout.*;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.payment.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationService;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 12: Secure Checkout & Payment Order Orchestration Engine Tests")
class CheckoutOrchestrationEngineTest {

    @Mock private CheckoutSessionRepository checkoutSessionRepository;
    @Mock private PaymentTransactionRepository paymentTransactionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private BillingOwnershipGuard billingOwnershipGuard;
    @Mock private PricingEngineService pricingEngineService;
    @Mock private CouponService couponService;
    @Mock private CouponRedemptionRepository couponRedemptionRepository;
    @Mock private SubscriptionPlanChangeService planChangeService;
    @Mock private PlanCatalogService planCatalogService;
    @Mock private PaymentProviderRegistry providerRegistry;
    @Mock private BillingNotificationService billingNotificationService;
    @Mock private SuperAdminBillingService superAdminBillingService;
    @Mock private BillingAuditLogRepository auditLogRepository;
    @Mock private Authentication authentication;
    @Mock private PaymentProviderAdapter paymentProviderAdapter;
    @Mock private com.hyrrapp.modules.billing.tax.service.TaxCalculationService taxCalculationService;
    @Mock private com.hyrrapp.modules.billing.idempotency.IdempotencyService idempotencyService;
    @Mock private com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService;
    @Mock private com.hyrrapp.modules.billing.risk.RiskEvaluationService riskEvaluationService;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private PaymentVerificationService paymentVerificationService;
    @Mock private SubscriptionActivationGuard subscriptionActivationGuard;

    private ObjectMapper objectMapper = new ObjectMapper();

    private CheckoutOrchestrationServiceImpl checkoutService;

    private User testUser;
    private BillingAccountEntity testBillingAccount;
    private SubscriptionPlanEntity testPlan;

    @BeforeEach
    void setUp() {
        checkoutService = new CheckoutOrchestrationServiceImpl(
                checkoutSessionRepository,
                paymentTransactionRepository,
                planRepository,
                subscriptionRepository,
                billingAccountRepository,
                billingOwnershipGuard,
                pricingEngineService,
                couponService,
                couponRedemptionRepository,
                planChangeService,
                planCatalogService,
                providerRegistry,
                billingNotificationService,
                superAdminBillingService,
                auditLogRepository,
                objectMapper,
                paymentVerificationService,
                subscriptionActivationGuard,
                idempotencyService,
                entitlementProvisioningService,
                taxCalculationService,
                riskEvaluationService,
                invoiceRepository
        );

        lenient().when(taxCalculationService.previewTax(any()))
                .thenAnswer(inv -> {
                    var request = (com.hyrrapp.modules.billing.dto.tax.TaxCalculationRequestDto) inv.getArgument(0);
                    BigDecimal tax = BigDecimal.ZERO.setScale(2);
                    return com.hyrrapp.modules.billing.dto.tax.TaxCalculationResultDto.builder()
                            .currency(request.getCurrency())
                            .grossAmount(request.getGrossAmount())
                            .discountAmount(request.getDiscountAmount())
                            .effectiveTaxRate(BigDecimal.ZERO.setScale(4))
                            .totalTaxAmount(tax)
                            .finalTotalAmount(request.getGrossAmount().subtract(request.getDiscountAmount()))
                            .build();
                });
        lenient().when(checkoutSessionRepository.findByCheckoutReferenceForUpdate(anyString()))
                .thenAnswer(inv -> checkoutSessionRepository.findByCheckoutReference(inv.getArgument(0)));
        lenient().when(idempotencyService.execute(anyString(), anyString(), anyLong(), any(), any(), any(), any()))
                .thenAnswer(inv -> ((java.util.function.Supplier<?>) inv.getArgument(6)).get());
        lenient().when(riskEvaluationService.evaluateRisk(any()))
                .thenReturn(com.hyrrapp.modules.billing.risk.dto.RiskAssessmentResultDto.builder()
                        .appliedDecision(com.hyrrapp.modules.billing.risk.RiskDecision.ALLOW)
                        .build());

        testUser = new User();
        testUser.setId(100L);
        testUser.setEmail("developer@hyrrapp.com");
        testUser.setName("Developer Yash");

        testBillingAccount = BillingAccountEntity.builder()
                .id(500L)
                .accountNumber("BA-100-TEST")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(100L)
                .billingEmail("developer@hyrrapp.com")
                .billingName("Developer Yash")
                .status(BillingAccountStatus.ACTIVE)
                .version(0L)
                .build();

        testPlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .code("PRO_TIER")
                .name("Professional Plan")
                .currency("INR")
                .price(new BigDecimal("2999.00"))
                .status(PlanStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .build();

        when(billingOwnershipGuard.resolvePrincipal(any())).thenReturn(testUser);
        when(billingOwnershipGuard.assertCanManageBillingAccount(any(), any())).thenReturn(testBillingAccount);
        when(billingAccountRepository.findByUserIdAndAccountType(100L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(testBillingAccount));
        when(planRepository.findById(2L)).thenReturn(Optional.of(testPlan));
        when(pricingEngineService.resolvePrice(eq(2L), any(), eq("INR"), any()))
                .thenReturn(PlanPriceSnapshot.builder()
                        .planId(2L)
                        .planCode("PRO_TIER")
                        .billingInterval(BillingInterval.MONTHLY)
                        .money(com.hyrrapp.modules.billing.domain.model.Money.of(new BigDecimal("2999.00"), "INR"))
                        .build());

        when(providerRegistry.getDefaultAdapter()).thenReturn(paymentProviderAdapter);
        when(providerRegistry.getAdapter(any())).thenReturn(paymentProviderAdapter);
        when(paymentProviderAdapter.getProviderType()).thenReturn(PaymentProviderType.RAZORPAY);

        when(checkoutSessionRepository.save(any(CheckoutSessionEntity.class)))
                .thenAnswer(inv -> {
                    CheckoutSessionEntity entity = inv.getArgument(0);
                    if (entity.getId() == null) entity.setId(10L);
                    return entity;
                });

        when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class)))
                .thenAnswer(inv -> {
                    PaymentTransactionEntity entity = inv.getArgument(0);
                    if (entity.getId() == null) entity.setId(88L);
                    return entity;
                });

        when(subscriptionRepository.save(any(SubscriptionEntity.class)))
                .thenAnswer(inv -> {
                    SubscriptionEntity sub = inv.getArgument(0);
                    if (sub.getId() == null) sub.setId(42L);
                    return sub;
                });

        when(superAdminBillingService.generateInvoice(any(PaymentTransactionEntity.class)))
                .thenAnswer(inv -> InvoiceEntity.builder()
                        .id(777L)
                        .invoiceNumber("INV-2026-TEST-001")
                        .billingAccountId(testBillingAccount.getId())
                        .status(InvoiceStatus.PAID)
                        .totalAmount(new BigDecimal("2999.00"))
                        .build());
    }

    // =========================================================================
    // 1. Checkout Session Creation & Authoritative Pricing Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Checkout Session Creation & Authoritative Pricing Tests")
    class SessionCreationAndPricingTests {

        @Test
        @DisplayName("Should create durable checkout session with authoritative price snapshot")
        void testCreateCheckoutSessionSuccess() {
            CreateCheckoutSessionRequest req = CreateCheckoutSessionRequest.builder()
                    .planId(2L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .idempotencyKey("idem-key-001")
                    .build();

            CheckoutSessionDto result = checkoutService.createCheckoutSession(req, authentication);

            assertThat(result).isNotNull();
            assertThat(result.getCheckoutReference()).startsWith("CHK-");
            assertThat(result.getBillingAccountId()).isEqualTo(500L);
            assertThat(result.getBaseAmount()).isEqualByComparingTo("2999.00");
            assertThat(result.getPayableAmount()).isEqualByComparingTo("2999.00");
            assertThat(result.getStatus()).isEqualTo(CheckoutStatus.CREATED);
            assertThat(result.getPricingSnapshot()).isNotNull();
            assertThat(result.getPricingSnapshot().getBasePrice()).isEqualByComparingTo("2999.00");
            assertThat(result.getExpiresAt()).isAfter(LocalDateTime.now().plusMinutes(25));

            verify(checkoutSessionRepository).save(any(CheckoutSessionEntity.class));
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Must fail closed when the tax service cannot produce an authoritative quote")
        void testCreateCheckoutFailsClosedWithoutTaxQuote() {
            doReturn(null).when(taxCalculationService).previewTax(any());
            CreateCheckoutSessionRequest req = CreateCheckoutSessionRequest.builder()
                    .planId(2L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .idempotencyKey("tax-quote-unavailable")
                    .build();

            assertThatThrownBy(() -> checkoutService.createCheckoutSession(req, authentication))
                    .isInstanceOf(com.hyrrapp.common.exception.ServiceUnavailableException.class);
            verify(checkoutSessionRepository, never()).save(any(CheckoutSessionEntity.class));
        }

        @Test
        @DisplayName("Should apply annual billing discount (20%) accurately on authoritative snapshot")
        void testAnnualBillingCalculation() {
            CreateCheckoutSessionRequest req = CreateCheckoutSessionRequest.builder()
                    .planId(2L)
                    .billingInterval(BillingInterval.ANNUAL)
                    .build();

            CheckoutSessionDto result = checkoutService.createCheckoutSession(req, authentication);

            // 2999 * 12 * 0.80 = 28790.40
            assertThat(result.getBaseAmount()).isEqualByComparingTo("28790.40");
            assertThat(result.getPayableAmount()).isEqualByComparingTo("28790.40");
        }

        @Test
        @DisplayName("Should reject checkout creation for nonexistent plan")
        void testCreateCheckoutNonexistentPlan() {
            when(planRepository.findById(999L)).thenReturn(Optional.empty());

            CreateCheckoutSessionRequest req = CreateCheckoutSessionRequest.builder()
                    .planId(999L)
                    .build();

            assertThatThrownBy(() -> checkoutService.createCheckoutSession(req, authentication))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Subscription plan not found");
        }
    }

    // =========================================================================
    // 2. Coupon & Proration Calculation Integration Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Coupon & Proration Calculation Integration Tests")
    class CouponAndProrationTests {

        @Test
        @DisplayName("Should validate and reserve coupon, applying discount to checkout session")
        void testCouponApplicationSuccess() {
            when(couponService.validateCoupon(any(), any()))
                    .thenReturn(CouponValidationResponse.builder()
                            .valid(true)
                            .code("SAVE30")
                            .discountAmount(new BigDecimal("899.70"))
                            .finalAmount(new BigDecimal("2099.30"))
                            .build());

            CreateCheckoutSessionRequest req = CreateCheckoutSessionRequest.builder()
                    .planId(2L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .couponCode("SAVE30")
                    .build();

            CheckoutSessionDto result = checkoutService.createCheckoutSession(req, authentication);

            assertThat(result.getCouponCode()).isEqualTo("SAVE30");
            assertThat(result.getDiscountAmount()).isEqualByComparingTo("899.70");
            assertThat(result.getPayableAmount()).isEqualByComparingTo("2099.30");

            verify(couponService).reserveCoupon(any(), any());
        }

        @Test
        @DisplayName("Should compute proration net due for PLAN_CHANGE operation type")
        void testPlanChangeProrationIntegration() {
            SubscriptionEntity activeSub = SubscriptionEntity.builder()
                    .id(55L)
                    .billingAccountId(500L)
                    .planId(1L)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findById(55L)).thenReturn(Optional.of(activeSub));

            when(planChangeService.previewPlanChange(eq(55L), any(), any()))
                    .thenReturn(PlanChangePreviewDto.builder()
                            .targetPrice(new BigDecimal("2999.00"))
                            .proratedUnusedAmount(new BigDecimal("500.00"))
                            .proratedChargeAmount(new BigDecimal("1500.00"))
                            .netAmountDue(new BigDecimal("1000.00"))
                            .build());

            CreateCheckoutSessionRequest req = CreateCheckoutSessionRequest.builder()
                    .planId(2L)
                    .operationType(CheckoutOperationType.PLAN_CHANGE)
                    .subscriptionId(55L)
                    .build();

            CheckoutSessionDto result = checkoutService.createCheckoutSession(req, authentication);

            assertThat(result.getOperationType()).isEqualTo(CheckoutOperationType.PLAN_CHANGE);
            assertThat(result.getProrationAmount()).isEqualByComparingTo("1000.00");
            assertThat(result.getPayableAmount()).isEqualByComparingTo("1000.00");
        }
    }

    // =========================================================================
    // 3. Payment Order Orchestration & Zero-Cost Bypasses
    // =========================================================================
    @Nested
    @DisplayName("3. Payment Order Orchestration & Gateway Integration")
    class PaymentOrderOrchestrationTests {

        @Test
        @DisplayName("Should initiate payment order with external gateway and transition to PAYMENT_PENDING")
        void testInitiatePaymentGatewaySuccess() {
            CheckoutSessionEntity session = CheckoutSessionEntity.builder()
                    .id(1L)
                    .checkoutReference("CHK-TEST-001")
                    .billingAccountId(500L)
                    .planId(2L)
                    .planCode("PRO_TIER")
                    .planName("Professional Plan")
                    .payableAmount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .status(CheckoutStatus.CREATED)
                    .provider(PaymentProviderType.RAZORPAY)
                    .expiresAt(LocalDateTime.now().plusMinutes(20))
                    .build();
            when(checkoutSessionRepository.findByCheckoutReference("CHK-TEST-001")).thenReturn(Optional.of(session));

            when(paymentProviderAdapter.createPaymentOrder(any()))
                    .thenReturn(PaymentOrderResult.builder()
                            .providerOrderId("order_rzp_12345")
                            .checkoutKeyId("rzp_test_key123")
                            .amount(new BigDecimal("2999.00"))
                            .currency("INR")
                            .status(PaymentNormalizedStatus.ORDER_PENDING)
                            .build());

            CheckoutPaymentOrderDto orderDto = checkoutService.initiatePayment("CHK-TEST-001", null, authentication);

            assertThat(orderDto).isNotNull();
            assertThat(orderDto.getProviderOrderId()).isEqualTo("order_rzp_12345");
            assertThat(orderDto.getCheckoutKeyId()).isEqualTo("rzp_test_key123");
            assertThat(orderDto.getStatus()).isEqualTo(CheckoutStatus.PAYMENT_PENDING);
            assertThat(orderDto.isZeroPaymentRequired()).isFalse();

            assertThat(session.getStatus()).isEqualTo(CheckoutStatus.PAYMENT_PENDING);
            assertThat(session.getProviderOrderId()).isEqualTo("order_rzp_12345");
        }

        @Test
        @DisplayName("Should immediately complete checkout on 100% discount / zero payable amount")
        void testZeroCostCheckoutCompletion() {
            CheckoutSessionEntity session = CheckoutSessionEntity.builder()
                    .id(2L)
                    .checkoutReference("CHK-ZERO-001")
                    .billingAccountId(500L)
                    .planId(2L)
                    .planCode("PRO_TIER")
                    .planName("Professional Plan")
                    .baseAmount(new BigDecimal("2999.00"))
                    .payableAmount(BigDecimal.ZERO)
                    .currency("INR")
                    .status(CheckoutStatus.CREATED)
                    .provider(PaymentProviderType.RAZORPAY)
                    .couponCode("FREE100")
                    .expiresAt(LocalDateTime.now().plusMinutes(20))
                    .build();
            when(checkoutSessionRepository.findByCheckoutReference("CHK-ZERO-001")).thenReturn(Optional.of(session));

            CheckoutPaymentOrderDto orderDto = checkoutService.initiatePayment("CHK-ZERO-001", null, authentication);

            assertThat(orderDto.isZeroPaymentRequired()).isTrue();
            assertThat(orderDto.getStatus()).isEqualTo(CheckoutStatus.COMPLETED);
            assertThat(session.getStatus()).isEqualTo(CheckoutStatus.COMPLETED);
            assertThat(session.getCompletedAt()).isNotNull();

            verify(paymentTransactionRepository, atLeastOnce()).save(any(PaymentTransactionEntity.class));
            verify(subscriptionRepository).save(any(SubscriptionEntity.class));
            verify(superAdminBillingService).generateInvoice(any(PaymentTransactionEntity.class));
        }
    }

    // =========================================================================
    // 4. Cryptographic Verification & Subscription Activation (SEC-01)
    // =========================================================================
    @Nested
    @DisplayName("4. Cryptographic Verification & Fail-Closed Security Tests")
    class CryptographicVerificationTests {

        @Test
        @DisplayName("Should cryptographically verify signature, complete checkout, and activate subscription")
        void testCompleteCheckoutVerificationSuccess() {
            CheckoutSessionEntity session = CheckoutSessionEntity.builder()
                    .id(1L)
                    .checkoutReference("CHK-TEST-001")
                    .billingAccountId(500L)
                    .planId(2L)
                    .payableAmount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .status(CheckoutStatus.PAYMENT_PENDING)
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_rzp_12345")
                    .paymentTransactionId(88L)
                    .expiresAt(LocalDateTime.now().plusMinutes(20))
                    .build();
            when(checkoutSessionRepository.findByCheckoutReference("CHK-TEST-001")).thenReturn(Optional.of(session));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(88L)
                    .transactionNo("TXN-001")
                    .billingAccountId(500L)
                    .status(TransactionStatus.PENDING)
                    .providerOrderId("order_rzp_12345")
                    .amount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .build();
            when(paymentTransactionRepository.findByProviderOrderId("order_rzp_12345")).thenReturn(Optional.of(tx));

            when(paymentVerificationService.verifyPayment(any(), any()))
                    .thenAnswer(inv -> {
                        tx.setStatus(TransactionStatus.SUCCEEDED);
                        return com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult.builder()
                                .verified(true)
                                .outcome(com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome.VERIFIED_SUCCESS)
                                .build();
                    });
            when(paymentProviderAdapter.verifyPaymentSignature("order_rzp_12345", "pay_999", "sig_valid_abc"))
                    .thenReturn(true);
            when(paymentProviderAdapter.getPaymentStatus("order_rzp_12345", "pay_999"))
                    .thenReturn(PaymentStatusResult.builder()
                            .provider(PaymentProviderType.RAZORPAY)
                            .providerOrderId("order_rzp_12345")
                            .providerPaymentId("pay_999")
                            .amount(new BigDecimal("2999.00"))
                            .currency("INR")
                            .status(PaymentNormalizedStatus.SUCCEEDED)
                            .build());

            CompleteCheckoutRequest req = CompleteCheckoutRequest.builder()
                    .providerOrderId("order_rzp_12345")
                    .providerPaymentId("pay_999")
                    .providerSignature("sig_valid_abc")
                    .build();

            CheckoutCompletionResultDto result = checkoutService.completeCheckout("CHK-TEST-001", req, authentication);

            assertThat(result.isVerified()).isTrue();
            assertThat(result.getCheckoutStatus()).isEqualTo(CheckoutStatus.COMPLETED);
            assertThat(result.getSubscriptionId()).isEqualTo(42L);
            assertThat(result.getInvoiceNumber()).isEqualTo("INV-2026-TEST-001");
            assertThat(session.getStatus()).isEqualTo(CheckoutStatus.COMPLETED);
            assertThat(tx.getStatus()).isEqualTo(TransactionStatus.SUCCEEDED);

            verify(superAdminBillingService).generateInvoice(tx);
            verify(billingNotificationService).sendPaymentConfirmationNotification(any(), any());
        }

        @Test
        @DisplayName("SEC-01: Should reject invalid signature, mark checkout FAILED, and throw SecurityException")
        void testCompleteCheckoutVerificationFailureFailClosed() {
            CheckoutSessionEntity session = CheckoutSessionEntity.builder()
                    .id(1L)
                    .checkoutReference("CHK-TEST-001")
                    .billingAccountId(500L)
                    .status(CheckoutStatus.PAYMENT_PENDING)
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_rzp_12345")
                    .expiresAt(LocalDateTime.now().plusMinutes(20))
                    .build();
            when(checkoutSessionRepository.findByCheckoutReference("CHK-TEST-001")).thenReturn(Optional.of(session));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(88L)
                    .billingAccountId(500L)
                    .status(TransactionStatus.PENDING)
                    .providerOrderId("order_rzp_12345")
                    .build();
            when(paymentTransactionRepository.findByProviderOrderId("order_rzp_12345")).thenReturn(Optional.of(tx));

            when(paymentVerificationService.verifyPayment(any(), any()))
                    .thenAnswer(inv -> {
                        tx.setStatus(TransactionStatus.FAILED);
                        return com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult.builder()
                                .verified(false)
                                .outcome(com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome.INVALID_SIGNATURE)
                                .discrepancyReason("Cryptographic signature verification failed")
                                .build();
                    });
            when(paymentProviderAdapter.verifyPaymentSignature(any(), any(), any())).thenReturn(false);

            CompleteCheckoutRequest req = CompleteCheckoutRequest.builder()
                    .providerOrderId("order_rzp_12345")
                    .providerPaymentId("pay_tampered")
                    .providerSignature("forged_signature")
                    .build();

            assertThatThrownBy(() -> checkoutService.completeCheckout("CHK-TEST-001", req, authentication))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Payment signature verification failed");

            assertThat(session.getStatus()).isEqualTo(CheckoutStatus.FAILED);
            assertThat(tx.getStatus()).isEqualTo(TransactionStatus.FAILED);
            verify(subscriptionRepository, never()).save(any());
        }
    }

    // =========================================================================
    // 5. Idempotency & Concurrency Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Idempotency & Duplicate Request Prevention Tests")
    class IdempotencyTests {

        @Test
        @DisplayName("Should return existing checkout session on duplicate request with same idempotency key")
        void testIdempotentSessionCreation() {
            CheckoutSessionEntity existingSession = CheckoutSessionEntity.builder()
                    .id(77L)
                    .checkoutReference("CHK-EXISTING-123")
                    .billingAccountId(500L)
                    .planId(2L)
                    .payableAmount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .status(CheckoutStatus.CREATED)
                    .idempotencyKey("idem-key-duplicate")
                    .build();

            org.springframework.test.util.ReflectionTestUtils.setField(checkoutService, "idempotencyService", null);
            when(checkoutSessionRepository.findByIdempotencyKeyAndBillingAccountId("idem-key-duplicate", 500L))
                    .thenReturn(Optional.of(existingSession));

            CreateCheckoutSessionRequest req = CreateCheckoutSessionRequest.builder()
                    .planId(2L)
                    .idempotencyKey("idem-key-duplicate")
                    .build();

            CheckoutSessionDto result = checkoutService.createCheckoutSession(req, authentication);

            assertThat(result.getCheckoutReference()).isEqualTo("CHK-EXISTING-123");
            verify(checkoutSessionRepository, never()).save(argThat(s -> !s.getId().equals(77L)));
        }

        @Test
        @DisplayName("Should return idempotent result on already completed checkout without re-charging")
        void testIdempotentCompletionOfAlreadyCompletedSession() {
            CheckoutSessionEntity completedSession = CheckoutSessionEntity.builder()
                    .id(1L)
                    .checkoutReference("CHK-COMPLETED-001")
                    .billingAccountId(500L)
                    .status(CheckoutStatus.COMPLETED)
                    .payableAmount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .completedAt(LocalDateTime.now().minusMinutes(5))
                    .build();
            when(checkoutSessionRepository.findByCheckoutReference("CHK-COMPLETED-001")).thenReturn(Optional.of(completedSession));

            CompleteCheckoutRequest req = CompleteCheckoutRequest.builder()
                    .providerOrderId("order_rzp_12345")
                    .providerPaymentId("pay_999")
                    .providerSignature("sig_valid_abc")
                    .build();

            CheckoutCompletionResultDto result = checkoutService.completeCheckout("CHK-COMPLETED-001", req, authentication);

            assertThat(result.isVerified()).isTrue();
            assertThat(result.getMessage()).contains("already completed");
            verify(paymentProviderAdapter, never()).verifyPaymentSignature(any(), any(), any());
        }
    }

    // =========================================================================
    // 6. Expiration Sweep, Cancellation & Safe Retry Tests
    // =========================================================================
    @Nested
    @DisplayName("6. Expiration Sweep, Cancellation & Retry Tests")
    class ExpirationAndRetryTests {

        @Test
        @DisplayName("Should cancel active checkout and release reserved coupon")
        void testCancelCheckoutSuccess() {
            CheckoutSessionEntity session = CheckoutSessionEntity.builder()
                    .id(1L)
                    .checkoutReference("CHK-CANCEL-001")
                    .billingAccountId(500L)
                    .payableAmount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .status(CheckoutStatus.CREATED)
                    .couponCode("SAVE20")
                    .build();
            when(checkoutSessionRepository.findByCheckoutReference("CHK-CANCEL-001")).thenReturn(Optional.of(session));

            CouponRedemptionEntity redemption = CouponRedemptionEntity.builder()
                    .couponCode("SAVE20")
                    .redemptionKey("RED-KEY-001")
                    .status(RedemptionStatus.RESERVED)
                    .build();
            when(couponRedemptionRepository.findByBillingAccountIdOrderByCreatedAtDesc(500L))
                    .thenReturn(List.of(redemption));

            CancelCheckoutRequest cancelReq = CancelCheckoutRequest.builder()
                    .reason("Customer changed mind")
                    .build();

            CheckoutSessionDto cancelled = checkoutService.cancelCheckout("CHK-CANCEL-001", cancelReq, authentication);

            assertThat(cancelled.getStatus()).isEqualTo(CheckoutStatus.CANCELLED);
            verify(couponService).releaseCouponReservation(eq("RED-KEY-001"), eq("Customer changed mind"), any());
        }

        @Test
        @DisplayName("Should expire sessions past TTL in background sweep and release coupons")
        void testProcessExpiredCheckoutsSweep() {
            CheckoutSessionEntity expiredSession1 = CheckoutSessionEntity.builder()
                    .id(101L)
                    .checkoutReference("CHK-EXP-01")
                    .billingAccountId(500L)
                    .status(CheckoutStatus.CREATED)
                    .couponCode("FLASH50")
                    .expiresAt(LocalDateTime.now().minusMinutes(5))
                    .build();

            when(checkoutSessionRepository.findExpiredSessions(any(), any()))
                    .thenReturn(List.of(expiredSession1));

            int count = checkoutService.processExpiredCheckouts();

            assertThat(count).isEqualTo(1);
            assertThat(expiredSession1.getStatus()).isEqualTo(CheckoutStatus.EXPIRED);
            verify(checkoutSessionRepository).save(expiredSession1);
        }

        @Test
        @DisplayName("Should reject initiation or completion of an expired checkout session")
        void testRejectPaymentOnExpiredCheckout() {
            CheckoutSessionEntity expiredSession = CheckoutSessionEntity.builder()
                    .id(1L)
                    .checkoutReference("CHK-EXPIRED")
                    .billingAccountId(500L)
                    .status(CheckoutStatus.CREATED)
                    .expiresAt(LocalDateTime.now().minusMinutes(10))
                    .build();
            when(checkoutSessionRepository.findByCheckoutReference("CHK-EXPIRED")).thenReturn(Optional.of(expiredSession));

            assertThatThrownBy(() -> checkoutService.initiatePayment("CHK-EXPIRED", null, authentication))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("expired");
        }

        @Test
        @DisplayName("Should allow safe retry of failed or expired checkout")
        void testRetryCheckoutSuccess() {
            CheckoutSessionEntity failedSession = CheckoutSessionEntity.builder()
                    .id(1L)
                    .checkoutReference("CHK-FAILED")
                    .billingAccountId(500L)
                    .planId(2L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .status(CheckoutStatus.FAILED)
                    .build();
            when(checkoutSessionRepository.findByCheckoutReference("CHK-FAILED")).thenReturn(Optional.of(failedSession));

            CheckoutSessionDto retried = checkoutService.retryCheckout("CHK-FAILED", authentication);

            assertThat(retried).isNotNull();
            assertThat(retried.getStatus()).isEqualTo(CheckoutStatus.CREATED);
            assertThat(retried.getCheckoutReference()).isNotEqualTo("CHK-FAILED");
        }
    }

    // =========================================================================
    // 7. Multi-Tenant Isolation & IDOR Defense Tests
    // =========================================================================
    @Nested
    @DisplayName("7. Multi-Tenant Isolation & IDOR Defense Tests")
    class MultiTenantIsolationTests {

        @Test
        @DisplayName("IDOR Defense: Should reject cross-account access to another tenant's checkout session")
        void testCrossAccountCheckoutAccessForbidden() {
            CheckoutSessionEntity alienSession = CheckoutSessionEntity.builder()
                    .id(999L)
                    .checkoutReference("CHK-ALIEN-999")
                    .billingAccountId(999L) // Alien tenant
                    .status(CheckoutStatus.CREATED)
                    .build();
            when(checkoutSessionRepository.findByCheckoutReference("CHK-ALIEN-999")).thenReturn(Optional.of(alienSession));

            doThrow(new AccessDeniedException("Access denied: You do not have permission to manage this billing account."))
                    .when(billingOwnershipGuard).assertCanManageBillingAccount(eq(authentication), eq(999L));

            assertThatThrownBy(() -> checkoutService.getCheckoutSession("CHK-ALIEN-999", authentication))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Access denied");
        }
    }

    // =========================================================================
    // 8. Administrative Operations & Visibility Tests
    // =========================================================================
    @Nested
    @DisplayName("8. Administrative Operations & Visibility Tests")
    class AdminOperationsTests {

        @Test
        @DisplayName("Should list checkouts across tenants for Super Admin")
        void testAdminListCheckouts() {
            CheckoutSessionEntity session = CheckoutSessionEntity.builder()
                    .id(1L)
                    .checkoutReference("CHK-ADMIN-01")
                    .billingAccountId(500L)
                    .status(CheckoutStatus.COMPLETED)
                    .payableAmount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .build();

            when(checkoutSessionRepository.findAll(any(PageRequest.class)))
                    .thenReturn(new PageImpl<>(List.of(session)));

            Page<CheckoutSessionDto> page = checkoutService.listAdminCheckouts(null, PageRequest.of(0, 10));

            assertThat(page.getTotalElements()).isEqualTo(1);
            assertThat(page.getContent().get(0).getCheckoutReference()).isEqualTo("CHK-ADMIN-01");
        }

        @Test
        @DisplayName("Should manually expire checkout session by Super Admin")
        void testAdminManualExpireCheckout() {
            CheckoutSessionEntity session = CheckoutSessionEntity.builder()
                    .id(50L)
                    .checkoutReference("CHK-TO-EXPIRE")
                    .billingAccountId(500L)
                    .payableAmount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .status(CheckoutStatus.PAYMENT_PENDING)
                    .build();
            when(checkoutSessionRepository.findById(50L)).thenReturn(Optional.of(session));

            CheckoutSessionDto expired = checkoutService.adminExpireCheckout(50L, "Suspected fraud session", "superadmin@hyrrapp.com");

            assertThat(expired.getStatus()).isEqualTo(CheckoutStatus.EXPIRED);
            verify(auditLogRepository).save(any());
        }
    }
}

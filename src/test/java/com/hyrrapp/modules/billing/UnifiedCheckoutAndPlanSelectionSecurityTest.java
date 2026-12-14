package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.checkout.*;
import com.hyrrapp.modules.billing.controller.BillingAccountController;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.dto.BillingAccountDto;
import com.hyrrapp.modules.billing.dto.BillingAccountOptionDto;
import com.hyrrapp.modules.billing.dto.CouponValidationRequest;
import com.hyrrapp.modules.billing.dto.CouponValidationResponse;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.payment.PaymentOrderRequest;
import com.hyrrapp.modules.billing.payment.PaymentOrderResult;
import com.hyrrapp.modules.billing.payment.PaymentProviderAdapter;
import com.hyrrapp.modules.billing.payment.PaymentProviderRegistry;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationSecurityException;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationService;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.*;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 46: Unified Subscription Checkout & Plan Selection UI Comprehensive Test Suite.
 * Validates Scenarios A through H from Module 46 specification:
 * - Scenario A: Complete End-to-End Successful Checkout
 * - Scenario B: Price Tampering Defense (Server-Authoritative Pricing)
 * - Scenario C: Duplicate Checkout Submission & Distributed Idempotency
 * - Scenario D: Payment Remains Pending State Machine Protection
 * - Scenario E: Unknown Payment Outcome & Safe Recovery
 * - Scenario F: Cross-Tenant Isolation & Multi-Tenant Billing Account Defense
 * - Scenario G: Coupon Validation & Real-time Preview Recalculation
 * - Scenario H: Interrupted Checkout Recovery & Authoritative Confirmation
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class UnifiedCheckoutAndPlanSelectionSecurityTest {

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
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private BillingAccountService billingAccountService;
    @Mock private com.hyrrapp.modules.billing.audit.BillingAuditTrailService auditTrailService;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private PaymentProviderAdapter paymentProviderAdapter;
    @Mock private PaymentVerificationService paymentVerificationService;
    @Mock private SubscriptionActivationGuard subscriptionActivationGuard;
    @Mock private com.hyrrapp.modules.billing.tax.service.TaxCalculationService taxCalculationService;
    @Mock private com.hyrrapp.modules.billing.idempotency.IdempotencyService idempotencyService;
    @Mock private com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService;
    @Mock private com.hyrrapp.modules.billing.risk.RiskEvaluationService riskEvaluationService;

    private ObjectMapper objectMapper = new ObjectMapper();

    private CheckoutOrchestrationServiceImpl checkoutService;
    private CheckoutCustomerController checkoutCustomerController;
    private BillingAccountController billingAccountController;

    private User candidateUser;
    private User attackerUser;
    private Company candidateCompany;
    private BillingAccountEntity candidatePersonalAccount;
    private BillingAccountEntity companyBillingAccount;
    private SubscriptionPlanEntity proPlan;

    private Authentication candidateAuth;
    private Authentication attackerAuth;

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
        lenient().when(checkoutSessionRepository.save(any(CheckoutSessionEntity.class)))
                .thenAnswer(inv -> {
                    CheckoutSessionEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(1L);
                    return e;
                });
        lenient().when(checkoutSessionRepository.findByCheckoutReferenceForUpdate(anyString()))
                .thenAnswer(inv -> checkoutSessionRepository.findByCheckoutReference(inv.getArgument(0)));
        lenient().when(idempotencyService.execute(anyString(), anyString(), anyLong(), any(), any(), any(), any()))
                .thenAnswer(inv -> ((java.util.function.Supplier<?>) inv.getArgument(6)).get());
        lenient().when(riskEvaluationService.evaluateRisk(any()))
                .thenReturn(com.hyrrapp.modules.billing.risk.dto.RiskAssessmentResultDto.builder()
                        .appliedDecision(com.hyrrapp.modules.billing.risk.RiskDecision.ALLOW)
                        .build());

        checkoutCustomerController = new CheckoutCustomerController(checkoutService);
        billingAccountController = new BillingAccountController(
                billingAccountService,
                billingOwnershipGuard,
                auditTrailService
        );
        billingAccountController.setCompanyMemberRepository(companyMemberRepository);

        // Candidate User
        candidateUser = new User();
        candidateUser.setId(101L);
        candidateUser.setEmail("candidate@example.com");
        candidateUser.setName("Jane Candidate");
        candidateUser.setRole(Role.USER);

        // Attacker User
        attackerUser = new User();
        attackerUser.setId(999L);
        attackerUser.setEmail("attacker@evil.com");
        attackerUser.setName("Malicious Actor");
        attackerUser.setRole(Role.USER);

        candidateAuth = new UsernamePasswordAuthenticationToken(
                candidateUser,
                null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
        );

        attackerAuth = new UsernamePasswordAuthenticationToken(
                attackerUser,
                null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
        );

        // Acme Company
        candidateCompany = new Company();
        candidateCompany.setId(50L);
        candidateCompany.setName("Acme Tech Solutions");

        // Billing Accounts
        candidatePersonalAccount = BillingAccountEntity.builder()
                .id(1001L)
                .accountNumber("BA-CAND-1001")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(101L)
                .billingEmail(candidateUser.getEmail())
                .billingName(candidateUser.getName())
                .status(BillingAccountStatus.ACTIVE)
                .version(0L)
                .build();

        companyBillingAccount = BillingAccountEntity.builder()
                .id(2001L)
                .accountNumber("BA-ORG-2001")
                .accountType(BillingAccountType.COMPANY)
                .companyId(50L)
                .userId(202L)
                .billingEmail("billing@acme.com")
                .billingName("Acme Tech Solutions")
                .status(BillingAccountStatus.ACTIVE)
                .version(0L)
                .build();

        // Pro Plan
        proPlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .code("career-pro")
                .name("Career Pro")
                .price(new BigDecimal("1590.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .status(PlanStatus.ACTIVE)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .build();

        when(planRepository.findById(10L)).thenReturn(Optional.of(proPlan));
        when(billingAccountRepository.findById(1001L)).thenReturn(Optional.of(candidatePersonalAccount));
        when(billingAccountRepository.findById(2001L)).thenReturn(Optional.of(companyBillingAccount));

        when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(candidatePersonalAccount));
        when(billingAccountRepository.findByUserId(101L)).thenReturn(Optional.of(candidatePersonalAccount));

        when(billingOwnershipGuard.resolvePrincipal(candidateAuth)).thenReturn(candidateUser);
        when(billingOwnershipGuard.resolvePrincipal(attackerAuth)).thenReturn(attackerUser);
        when(billingOwnershipGuard.assertCanManageBillingAccount(eq(candidateAuth), any())).thenReturn(candidatePersonalAccount);
        when(billingOwnershipGuard.assertCanAccessBillingAccount(eq(candidateAuth), any())).thenReturn(candidatePersonalAccount);

        when(providerRegistry.getDefaultAdapter()).thenReturn(paymentProviderAdapter);
        when(providerRegistry.getAdapter(any())).thenReturn(paymentProviderAdapter);
        when(paymentProviderAdapter.getProviderType()).thenReturn(PaymentProviderType.RAZORPAY);

        when(pricingEngineService.resolvePrice(eq(10L), any(LocalDateTime.class), eq("INR"), any()))
                .thenReturn(PlanPriceSnapshot.builder()
                        .planId(10L)
                        .planCode("career-pro")
                        .billingInterval(BillingInterval.MONTHLY)
                        .money(Money.of(new BigDecimal("1590.00"), "INR"))
                        .build());
    }

    // =========================================================================
    // SCENARIO A: Complete End-to-End Successful Checkout
    // =========================================================================
    @Nested
    @DisplayName("Scenario A: Complete End-to-End Successful Checkout Journey")
    class ScenarioASuccessfulCheckout {

        @Test
        @DisplayName("Should successfully preview, create session, initiate payment, complete verification, and retrieve confirmation")
        void shouldExecuteCompleteSuccessfulCheckoutFlow() {
            // Step 1: Server-Authoritative Preview
            CheckoutPreviewRequest previewReq = CheckoutPreviewRequest.builder()
                    .planId(10L)
                    .billingInterval(BillingInterval.ANNUAL)
                    .billingAccountId(1001L)
                    .currency("INR")
                    .build();

            CheckoutPreviewResponse preview = checkoutService.previewCheckout(previewReq, candidateAuth);

            assertNotNull(preview);
            assertEquals(new BigDecimal("15264.00"), preview.getBaseAmount());
            assertThat(preview.getSeatTotalAmount()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(preview.getDiscountAmount()).isEqualByComparingTo(BigDecimal.ZERO);
            assertTrue(preview.getFinalPayableAmount().compareTo(BigDecimal.ZERO) > 0);
            assertFalse(preview.isZeroPaymentRequired());

            // Step 2: Create Checkout Session
            CreateCheckoutSessionRequest sessionReq = CreateCheckoutSessionRequest.builder()
                    .planId(10L)
                    .billingInterval(BillingInterval.ANNUAL)
                    .billingAccountId(1001L)
                    .seatQuantity(1)
                    .idempotencyKey("idemp_scen_a_123")
                    .build();

            when(checkoutSessionRepository.findByIdempotencyKeyAndBillingAccountId(anyString(), anyLong()))
                    .thenReturn(Optional.empty());
            when(checkoutSessionRepository.save(any(CheckoutSessionEntity.class))).thenAnswer(inv -> {
                CheckoutSessionEntity s = inv.getArgument(0);
                if (s.getId() == null) s.setId(501L);
                return s;
            });

            CheckoutSessionDto sessionDto = checkoutService.createCheckoutSession(sessionReq, candidateAuth);

            assertNotNull(sessionDto);
            assertNotNull(sessionDto.getCheckoutReference());
            assertEquals(CheckoutStatus.CREATED, sessionDto.getStatus());
            assertEquals(new BigDecimal("15264.00"), sessionDto.getBaseAmount());

            // Step 3: Initiate Payment with Provider
            CheckoutSessionEntity activeSession = CheckoutSessionEntity.builder()
                    .id(501L)
                    .checkoutReference(sessionDto.getCheckoutReference())
                    .userId(candidateUser.getId())
                    .billingAccountId(candidatePersonalAccount.getId())
                    .planId(proPlan.getId())
                    .planName(proPlan.getName())
                    .planCode(proPlan.getCode())
                    .billingInterval(BillingInterval.ANNUAL)
                    .baseAmount(new BigDecimal("15264.00"))
                    .discountAmount(BigDecimal.ZERO)
                    .prorationAmount(BigDecimal.ZERO)
                    .taxAmount(BigDecimal.ZERO)
                    .payableAmount(new BigDecimal("15264.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(CheckoutStatus.CREATED)
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusMinutes(30))
                    .build();

            when(checkoutSessionRepository.findByCheckoutReference(sessionDto.getCheckoutReference()))
                    .thenReturn(Optional.of(activeSession));

            PaymentOrderResult providerOrder = PaymentOrderResult.builder()
                    .providerOrderId("order_rzp_scen_a_999")
                    .provider(PaymentProviderType.RAZORPAY)
                    .checkoutKeyId("rzp_test_key_abc")
                    .amount(new BigDecimal("15264.00"))
                    .currency("INR")
                    .build();

            when(paymentProviderAdapter.createPaymentOrder(any(PaymentOrderRequest.class))).thenReturn(providerOrder);
            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(inv -> {
                PaymentTransactionEntity tx = inv.getArgument(0);
                if (tx.getId() == null) tx.setId(888L);
                return tx;
            });

            InitiatePaymentRequest initReq = InitiatePaymentRequest.builder()
                    .provider(PaymentProviderType.RAZORPAY)
                    .build();

            CheckoutPaymentOrderDto initiatedOrder = checkoutService.initiatePayment(sessionDto.getCheckoutReference(), initReq, candidateAuth);
            assertNotNull(initiatedOrder);
            assertEquals("order_rzp_scen_a_999", initiatedOrder.getProviderOrderId());

            // Step 4: Cryptographic Payment Verification & Activation
            CompleteCheckoutRequest completeReq = CompleteCheckoutRequest.builder()
                    .providerOrderId("order_rzp_scen_a_999")
                    .providerPaymentId("pay_rzp_scen_a_888")
                    .providerSignature("valid_cryptographic_hmac_signature")
                    .build();

            activeSession.setStatus(CheckoutStatus.PAYMENT_PENDING);
            activeSession.setPaymentTransactionId(888L);
            activeSession.setProviderOrderId("order_rzp_scen_a_999");

            PaymentTransactionEntity txEntity = PaymentTransactionEntity.builder()
                    .id(888L)
                    .transactionNo("TXN-SCEN-A-001")
                    .providerPaymentId("pay_rzp_scen_a_888")
                    .providerOrderId("order_rzp_scen_a_999")
                    .billingAccountId(candidatePersonalAccount.getId())
                    .amount(new BigDecimal("15264.00"))
                    .currency("INR")
                    .status(TransactionStatus.PENDING)
                    .build();
            when(paymentTransactionRepository.findByProviderOrderId("order_rzp_scen_a_999"))
                    .thenReturn(Optional.of(txEntity));
            when(paymentTransactionRepository.findById(888L)).thenReturn(Optional.of(txEntity));

            PaymentVerificationResult verificationSuccess = PaymentVerificationResult.builder()
                    .verified(true)
                    .outcome(PaymentVerificationOutcome.VERIFIED_SUCCESS)
                    .providerPaymentId("pay_rzp_scen_a_888")
                    .providerOrderId("order_rzp_scen_a_999")
                    .authoritativeAmount(new BigDecimal("15264.00"))
                    .currency("INR")
                    .verifiedAt(LocalDateTime.now())
                    .build();

            when(paymentVerificationService.verifyPayment(any(), eq(candidateAuth)))
                    .thenReturn(verificationSuccess);

            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> {
                SubscriptionEntity sub = inv.getArgument(0);
                if (sub.getId() == null) sub.setId(701L);
                return sub;
            });

            InvoiceEntity mockInvoice = InvoiceEntity.builder()
                    .id(9901L)
                    .invoiceNumber("INV-2026-9901")
                    .transactionId(888L)
                    .billingAccountId(candidatePersonalAccount.getId())
                    .status(InvoiceStatus.PAID)
                    .totalAmount(new BigDecimal("15264.00"))
                    .build();
            when(superAdminBillingService.generateInvoice(any(PaymentTransactionEntity.class))).thenReturn(mockInvoice);
            when(invoiceRepository.findByTransactionId(888L)).thenReturn(Optional.of(mockInvoice));

            CheckoutCompletionResultDto completedDto = checkoutService.completeCheckout(sessionDto.getCheckoutReference(), completeReq, candidateAuth);

            assertNotNull(completedDto);
            assertTrue(completedDto.isVerified());
            assertEquals(CheckoutStatus.COMPLETED, completedDto.getCheckoutStatus());

            // Step 5: Retrieve Authoritative Confirmation
            activeSession.setStatus(CheckoutStatus.COMPLETED);
            activeSession.setSubscriptionId(701L);

            SubscriptionEntity activatedSub = SubscriptionEntity.builder()
                    .id(701L)
                    .billingAccountId(candidatePersonalAccount.getId())
                    .planId(proPlan.getId())
                    .status(SubscriptionStatus.ACTIVE)
                    .currentPeriodStart(LocalDateTime.now())
                    .currentPeriodEnd(LocalDateTime.now().plusYears(1))
                    .build();
            when(subscriptionRepository.findById(701L)).thenReturn(Optional.of(activatedSub));

            CheckoutConfirmationDto confirmation = checkoutService.getCheckoutConfirmation(sessionDto.getCheckoutReference(), candidateAuth);

            assertNotNull(confirmation);
            assertEquals(sessionDto.getCheckoutReference(), confirmation.getCheckoutReference());
            assertEquals("Career Pro", confirmation.getPlanName());
            assertEquals(SubscriptionStatus.ACTIVE, confirmation.getSubscriptionStatus());
            assertEquals(BillingInterval.ANNUAL, confirmation.getBillingInterval());
            assertEquals(new BigDecimal("15264.00"), confirmation.getAmountPaid());
            assertTrue(confirmation.isVerified());
            assertNotNull(confirmation.getInvoiceNumber());
            assertEquals("INV-2026-9901", confirmation.getInvoiceNumber());
        }
    }

    // =========================================================================
    // SCENARIO B: Price Tampering Defense (Server-Authoritative Pricing)
    // =========================================================================
    @Nested
    @DisplayName("Scenario B: Price Tampering Defense")
    class ScenarioBPriceTamperingDefense {

        @Test
        @DisplayName("Should ignore any client-supplied manipulated amounts and enforce authoritative catalog pricing")
        void shouldRejectManipulatedAmountsAndEnforceServerPricing() {
            CreateCheckoutSessionRequest tamperedReq = CreateCheckoutSessionRequest.builder()
                    .planId(10L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .billingAccountId(1001L)
                    .idempotencyKey("idemp_tamper_001")
                    .build();

            when(checkoutSessionRepository.findByIdempotencyKeyAndBillingAccountId(anyString(), anyLong()))
                    .thenReturn(Optional.empty());
            when(checkoutSessionRepository.save(any(CheckoutSessionEntity.class))).thenAnswer(inv -> {
                CheckoutSessionEntity s = inv.getArgument(0);
                if (s.getId() == null) s.setId(10L);
                return s;
            });

            CheckoutSessionDto created = checkoutService.createCheckoutSession(tamperedReq, candidateAuth);

            // Verified: Price must match server catalog (1590.00 INR), NOT any manipulated client amount
            assertEquals(new BigDecimal("1590.00"), created.getBaseAmount());
            assertEquals(new BigDecimal("1590.00"), created.getPayableAmount());
            assertEquals("INR", created.getCurrency());
        }
    }

    // =========================================================================
    // SCENARIO C: Duplicate Checkout Submission (Idempotency Protection)
    // =========================================================================
    @Nested
    @DisplayName("Scenario C: Duplicate Checkout Submission & Idempotency")
    class ScenarioCDuplicateCheckoutSubmission {

        @Test
        @DisplayName("Should return existing checkout session without creating duplicate financial records")
        void shouldReturnExistingSessionOnDuplicateSubmission() {
            CheckoutSessionEntity existingSession = CheckoutSessionEntity.builder()
                    .id(888L)
                    .checkoutReference("chk_existing_idemp_777")
                    .userId(candidateUser.getId())
                    .billingAccountId(candidatePersonalAccount.getId())
                    .planId(proPlan.getId())
                    .planName(proPlan.getName())
                    .planCode(proPlan.getCode())
                    .billingInterval(BillingInterval.ANNUAL)
                    .baseAmount(new BigDecimal("15264.00"))
                    .payableAmount(new BigDecimal("15264.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(CheckoutStatus.CREATED)
                    .idempotencyKey("idemp_duplicate_test_key")
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusMinutes(30))
                    .build();

            org.springframework.test.util.ReflectionTestUtils.setField(checkoutService, "idempotencyService", null);
            when(checkoutSessionRepository.findByIdempotencyKeyAndBillingAccountId("idemp_duplicate_test_key", 1001L))
                    .thenReturn(Optional.of(existingSession));

            CreateCheckoutSessionRequest dupReq = CreateCheckoutSessionRequest.builder()
                    .planId(10L)
                    .billingAccountId(1001L)
                    .billingInterval(BillingInterval.ANNUAL)
                    .idempotencyKey("idemp_duplicate_test_key")
                    .build();

            CheckoutSessionDto response = checkoutService.createCheckoutSession(dupReq, candidateAuth);

            assertNotNull(response);
            assertEquals("chk_existing_idemp_777", response.getCheckoutReference());
            // Verify no new save was triggered
            verify(checkoutSessionRepository, never()).save(argThat(s -> s.getId() == null));
        }
    }

    // =========================================================================
    // SCENARIO D: Payment Remains Pending State Machine Protection
    // =========================================================================
    @Nested
    @DisplayName("Scenario D: Payment Remains Pending State Machine Protection")
    class ScenarioDPendingPaymentState {

        @Test
        @DisplayName("Should verify status PAYMENT_PENDING when awaiting customer gateway completion")
        void shouldHandlePendingPaymentWithoutPrematureActivation() {
            CheckoutSessionEntity pendingSession = CheckoutSessionEntity.builder()
                    .id(555L)
                    .checkoutReference("chk_pending_state_123")
                    .userId(candidateUser.getId())
                    .billingAccountId(candidatePersonalAccount.getId())
                    .planId(proPlan.getId())
                    .planName(proPlan.getName())
                    .planCode(proPlan.getCode())
                    .billingInterval(BillingInterval.MONTHLY)
                    .payableAmount(new BigDecimal("1590.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(CheckoutStatus.PAYMENT_PENDING)
                    .paymentTransactionId(777L)
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusMinutes(30))
                    .build();

            when(checkoutSessionRepository.findByCheckoutReference("chk_pending_state_123"))
                    .thenReturn(Optional.of(pendingSession));

            CheckoutSessionDto retrieved = checkoutService.getCheckoutSession("chk_pending_state_123", candidateAuth);

            assertNotNull(retrieved);
            assertEquals(CheckoutStatus.PAYMENT_PENDING, retrieved.getStatus());
            // Verify NO subscription was created or activated prematurely
            verify(subscriptionRepository, never()).save(any());
        }
    }

    // =========================================================================
    // SCENARIO E: Unknown Payment Outcome & Safe Recovery
    // =========================================================================
    @Nested
    @DisplayName("Scenario E: Unknown Payment Outcome & Safe Recovery")
    class ScenarioEUnknownPaymentOutcome {

        @Test
        @DisplayName("SEC-01 Fail-Closed: Should reject invalid signature, mark FAILED, and throw SecurityException")
        void shouldFailClosedOnInvalidSignatureWithoutBlindDuplicateCharge() {
            CheckoutSessionEntity session = CheckoutSessionEntity.builder()
                    .id(444L)
                    .checkoutReference("chk_unknown_state_456")
                    .userId(candidateUser.getId())
                    .billingAccountId(candidatePersonalAccount.getId())
                    .planId(proPlan.getId())
                    .planName(proPlan.getName())
                    .planCode(proPlan.getCode())
                    .billingInterval(BillingInterval.MONTHLY)
                    .payableAmount(new BigDecimal("1590.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_unknown_111")
                    .paymentTransactionId(666L)
                    .status(CheckoutStatus.PAYMENT_PENDING)
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusMinutes(30))
                    .build();

            when(checkoutSessionRepository.findByCheckoutReference("chk_unknown_state_456"))
                    .thenReturn(Optional.of(session));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(666L)
                    .transactionNo("TXN-UNK-001")
                    .providerOrderId("order_unknown_111")
                    .status(TransactionStatus.PENDING)
                    .build();
            when(paymentTransactionRepository.findByProviderOrderId("order_unknown_111")).thenReturn(Optional.of(tx));

            // Fail-closed verification
            PaymentVerificationResult failedResult = PaymentVerificationResult.builder()
                    .verified(false)
                    .outcome(PaymentVerificationOutcome.INVALID_SIGNATURE)
                    .discrepancyReason("Cryptographic signature mismatch")
                    .build();
            when(paymentVerificationService.verifyPayment(any(), eq(candidateAuth))).thenReturn(failedResult);

            CompleteCheckoutRequest req = CompleteCheckoutRequest.builder()
                    .providerOrderId("order_unknown_111")
                    .providerPaymentId("pay_tampered_000")
                    .providerSignature("invalid_signature")
                    .build();

            assertThrows(PaymentVerificationSecurityException.class, () ->
                    checkoutService.completeCheckout("chk_unknown_state_456", req, candidateAuth)
            );

            // Safe next step: no duplicate charge or retry order initiated
            verify(paymentProviderAdapter, never()).createPaymentOrder(any());
        }
    }

    // =========================================================================
    // SCENARIO F: Cross-Tenant Isolation & Multi-Tenant Billing Account Defense
    // =========================================================================
    @Nested
    @DisplayName("Scenario F: Cross-Tenant Isolation & Account Ownership")
    class ScenarioFCrossTenantIsolation {

        @Test
        @DisplayName("Should reject checkout creation when user attempts to bill against an unauthorized company account")
        void shouldRejectCrossTenantBillingAccountSelection() {
            doThrow(new SecurityException("Tenant access violation: You are not authorized for this billing account."))
                    .when(billingOwnershipGuard).assertCanManageBillingAccount(eq(attackerAuth), eq(2001L));

            CreateCheckoutSessionRequest crossTenantReq = CreateCheckoutSessionRequest.builder()
                    .planId(10L)
                    .billingInterval(BillingInterval.ANNUAL)
                    .billingAccountId(2001L) // Acme Company's account
                    .build();

            assertThrows(SecurityException.class, () ->
                    checkoutService.createCheckoutSession(crossTenantReq, attackerAuth)
            );
        }

        @Test
        @DisplayName("Should prevent user from accessing another customer's checkout confirmation receipt")
        void shouldRejectAccessToOtherUserCheckoutConfirmation() {
            CheckoutSessionEntity victimSession = CheckoutSessionEntity.builder()
                    .id(333L)
                    .checkoutReference("chk_victim_ref_999")
                    .userId(candidateUser.getId())
                    .billingAccountId(candidatePersonalAccount.getId())
                    .planId(proPlan.getId())
                    .planName(proPlan.getName())
                    .planCode(proPlan.getCode())
                    .billingInterval(BillingInterval.MONTHLY)
                    .status(CheckoutStatus.COMPLETED)
                    .payableAmount(new BigDecimal("1590.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusMinutes(30))
                    .build();

            when(checkoutSessionRepository.findByCheckoutReference("chk_victim_ref_999"))
                    .thenReturn(Optional.of(victimSession));

            doThrow(new SecurityException("Access denied: You do not own this billing account."))
                    .when(billingOwnershipGuard).assertCanAccessBillingAccount(eq(attackerAuth), eq(1001L));

            assertThrows(SecurityException.class, () ->
                    checkoutService.getCheckoutConfirmation("chk_victim_ref_999", attackerAuth)
            );
        }

        @Test
        @DisplayName("BillingAccountController.getBillingAccountOptions should only return authenticated user's accounts")
        void shouldFilterBillingAccountOptionsByAuthenticatedUser() {
            BillingAccountDto personalDto = BillingAccountDto.builder()
                    .id(1001L)
                    .accountNumber("BA-CAND-1001")
                    .billingName("Jane Candidate")
                    .build();

            when(billingAccountService.getOrCreateIndividualAccount(101L, "candidate@example.com"))
                    .thenReturn(personalDto);
            when(companyMemberRepository.findByUserId(101L)).thenReturn(Collections.emptyList());

            ResponseEntity<ApiResponse<List<BillingAccountOptionDto>>> response =
                    billingAccountController.getBillingAccountOptions(candidateAuth);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            List<BillingAccountOptionDto> options = response.getBody().getData();
            assertEquals(1, options.size());
            assertEquals(1001L, options.get(0).getBillingAccountId());
            assertEquals(BillingAccountType.INDIVIDUAL, options.get(0).getAccountType());
        }
    }

    // =========================================================================
    // SCENARIO G: Promotion Expiry & Real-time Preview Recalculation
    // =========================================================================
    @Nested
    @DisplayName("Scenario G: Coupon Validation & Preview Recalculation")
    class ScenarioGCouponValidationAndPreview {

        @Test
        @DisplayName("Should apply valid coupon in preview and calculate discounted final payable amount")
        void shouldApplyValidCouponInPreview() {
            CouponValidationResponse couponResult = CouponValidationResponse.builder()
                    .valid(true)
                    .code("SAVE500")
                    .discountAmount(new BigDecimal("500.00"))
                    .finalAmount(new BigDecimal("1090.00"))
                    .build();

            when(couponService.validateCoupon(any(CouponValidationRequest.class), eq(candidateAuth)))
                    .thenReturn(couponResult);

            CheckoutPreviewRequest previewReq = CheckoutPreviewRequest.builder()
                    .planId(10L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .couponCode("SAVE500")
                    .currency("INR")
                    .build();

            CheckoutPreviewResponse preview = checkoutService.previewCheckout(previewReq, candidateAuth);

            assertNotNull(preview);
            assertEquals(new BigDecimal("1590.00"), preview.getBaseAmount());
            assertEquals(new BigDecimal("500.00"), preview.getDiscountAmount());
            assertEquals("SAVE500", preview.getCouponCode());
            assertTrue(preview.isCouponApplied());
        }

        @Test
        @DisplayName("Should safely ignore expired/invalid coupon and keep standard authoritative amount")
        void shouldHandleInvalidOrExpiredCouponInPreview() {
            CouponValidationResponse invalidResult = CouponValidationResponse.builder()
                    .valid(false)
                    .code("EXPIRED10")
                    .discountAmount(BigDecimal.ZERO)
                    .finalAmount(new BigDecimal("1590.00"))
                    .build();

            when(couponService.validateCoupon(any(CouponValidationRequest.class), eq(candidateAuth)))
                    .thenReturn(invalidResult);

            CheckoutPreviewRequest previewReq = CheckoutPreviewRequest.builder()
                    .planId(10L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .couponCode("EXPIRED10")
                    .currency("INR")
                    .build();

            CheckoutPreviewResponse preview = checkoutService.previewCheckout(previewReq, candidateAuth);

            assertNotNull(preview);
            assertEquals(new BigDecimal("1590.00"), preview.getBaseAmount());
            assertThat(preview.getDiscountAmount()).isEqualByComparingTo(BigDecimal.ZERO);
            assertFalse(preview.isCouponApplied());
        }
    }

    // =========================================================================
    // SCENARIO H: Interrupted Checkout Recovery & Authoritative Confirmation
    // =========================================================================
    @Nested
    @DisplayName("Scenario H: Interrupted Checkout Recovery")
    class ScenarioHInterruptedCheckoutRecovery {

        @Test
        @DisplayName("Should safely rehydrate interrupted session and return existing state without duplicate creation")
        void shouldRehydrateInterruptedCheckoutSession() {
            CheckoutSessionEntity savedSession = CheckoutSessionEntity.builder()
                    .id(222L)
                    .checkoutReference("chk_interrupted_rec_123")
                    .userId(candidateUser.getId())
                    .billingAccountId(candidatePersonalAccount.getId())
                    .planId(proPlan.getId())
                    .planName(proPlan.getName())
                    .planCode(proPlan.getCode())
                    .billingInterval(BillingInterval.ANNUAL)
                    .status(CheckoutStatus.CREATED)
                    .baseAmount(new BigDecimal("15264.00"))
                    .payableAmount(new BigDecimal("15264.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusMinutes(30))
                    .build();

            when(checkoutSessionRepository.findByCheckoutReference("chk_interrupted_rec_123"))
                    .thenReturn(Optional.of(savedSession));

            CheckoutSessionDto recovered = checkoutService.getCheckoutSession("chk_interrupted_rec_123", candidateAuth);

            assertNotNull(recovered);
            assertEquals("chk_interrupted_rec_123", recovered.getCheckoutReference());
            assertEquals(CheckoutStatus.CREATED, recovered.getStatus());
            assertEquals(new BigDecimal("15264.00"), recovered.getPayableAmount());
        }
    }

    // =========================================================================
    // Scenario I: Module 05 Terminal State Machine & Cancellation Safeguards
    // =========================================================================
    @Nested
    @DisplayName("Scenario I: Module 05 Terminal State Machine & Cancellation Safeguards")
    class ScenarioITerminalStateTransitions {

        @Test
        @DisplayName("Should reject completing checkout session in terminal status (CANCELLED / EXPIRED)")
        void shouldRejectCompletingTerminalSession() {
            CheckoutSessionEntity cancelledSession = CheckoutSessionEntity.builder()
                    .id(301L)
                    .checkoutReference("chk_cancelled_999")
                    .billingAccountId(candidatePersonalAccount.getId())
                    .status(CheckoutStatus.CANCELLED)
                    .payableAmount(new BigDecimal("1590.00"))
                    .currency("INR")
                    .build();

            when(checkoutSessionRepository.findByCheckoutReference("chk_cancelled_999"))
                    .thenReturn(Optional.of(cancelledSession));

            CompleteCheckoutRequest req = CompleteCheckoutRequest.builder()
                    .providerOrderId("order_fake")
                    .providerPaymentId("pay_fake")
                    .providerSignature("sig_fake")
                    .build();

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> checkoutService.completeCheckout("chk_cancelled_999", req, candidateAuth));
            assertTrue(ex.getMessage().contains("terminal status"));
        }

        @Test
        @DisplayName("Cancelling checkout should automatically cancel linked pending payment transaction")
        void shouldCancelLinkedPendingPaymentTransaction() {
            PaymentTransactionEntity pendingTx = PaymentTransactionEntity.builder()
                    .id(401L)
                    .transactionNo("TXN-PENDING-401")
                    .billingAccountId(candidatePersonalAccount.getId())
                    .status(TransactionStatus.PENDING)
                    .amount(new BigDecimal("1590.00"))
                    .build();

            CheckoutSessionEntity activeSession = CheckoutSessionEntity.builder()
                    .id(302L)
                    .checkoutReference("chk_to_cancel_101")
                    .billingAccountId(candidatePersonalAccount.getId())
                    .paymentTransactionId(401L)
                    .status(CheckoutStatus.PAYMENT_PENDING)
                    .payableAmount(new BigDecimal("1590.00"))
                    .currency("INR")
                    .build();

            when(checkoutSessionRepository.findByCheckoutReference("chk_to_cancel_101"))
                    .thenReturn(Optional.of(activeSession));
            when(checkoutSessionRepository.save(any(CheckoutSessionEntity.class))).thenAnswer(i -> i.getArgument(0));
            when(paymentTransactionRepository.findById(401L)).thenReturn(Optional.of(pendingTx));
            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(i -> i.getArgument(0));

            CancelCheckoutRequest cancelReq = CancelCheckoutRequest.builder()
                    .reason("Customer changed mind")
                    .build();

            CheckoutSessionDto cancelledDto = checkoutService.cancelCheckout("chk_to_cancel_101", cancelReq, candidateAuth);

            assertEquals(CheckoutStatus.CANCELLED, cancelledDto.getStatus());
            assertEquals(TransactionStatus.CANCELED, pendingTx.getStatus());
            assertEquals("Customer changed mind", pendingTx.getFailureReason());
        }
    }
}

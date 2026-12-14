package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.controller.DunningCustomerController;
import com.hyrrapp.modules.billing.controller.SubscriptionLifecycleCustomerController;
import com.hyrrapp.modules.billing.controller.SubscriptionPlanChangeController;
import com.hyrrapp.modules.billing.domain.model.ProrationCalculationResult;
import com.hyrrapp.modules.billing.domain.service.ProrationCalculator;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.dunning.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import com.hyrrapp.modules.billing.service.impl.SubscriptionPlanChangeServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 47: Customer Subscription Management & Lifecycle UI Test Suite.
 * Validates Scenarios A through H:
 * - Scenario A: View an active subscription
 * - Scenario B: Upgrade a subscription
 * - Scenario C: Downgrade a subscription
 * - Scenario D: Cancel at period end
 * - Scenario E: Reverse cancellation
 * - Scenario F: Recover a past-due subscription
 * - Scenario G: Cross-tenant attack prevention
 * - Scenario H: Concurrent lifecycle changes and idempotency defense
 * - Plus: Eligible plans discovery, authoritative cancellation preview, and state-based resumption.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 47: Customer Subscription Management & Lifecycle Security Tests")
public class CustomerSubscriptionManagementAndLifecycleSecurityTest {

    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private SubscriptionCancellationRepository cancellationRepository;
    @Mock private SubscriptionLifecycleEventRepository eventRepository;
    @Mock private PaymentRecoveryCaseRepository recoveryCaseRepository;
    @Mock private PaymentRecoveryAttemptRepository recoveryAttemptRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private PlanChangeOperationRepository planChangeOperationRepository;
    @Mock private PaymentTransactionRepository paymentTransactionRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private BillingAuditLogRepository auditLogRepository;
    @Mock private PricingEngineService pricingEngineService;
    @Mock private ProrationCalculator prorationCalculator;
    @Mock private SubscriptionLifecycleService lifecycleService;
    @Mock private SubscriptionTransitionPolicy transitionPolicy;
    @Mock private EntitlementProvisioningService entitlementProvisioningService;
    @Mock private BillingNotificationService notificationService;
    @Mock private PaymentRecoveryService recoveryService;
    @Mock private BillingOwnershipGuard billingOwnershipGuard;

    private SubscriptionLifecycleManagerImpl lifecycleManager;
    private SubscriptionLifecycleCustomerController lifecycleController;
    private SubscriptionPlanChangeServiceImpl planChangeService;
    private SubscriptionPlanChangeController planChangeController;
    private DunningCustomerController dunningCustomerController;

    private User candidateUser;
    private User companyOwnerUser;
    private User attackerUser;

    private BillingAccountEntity candidateAccount;
    private BillingAccountEntity companyAccount;

    private SubscriptionPlanEntity basicPlan;
    private SubscriptionPlanEntity proPlan;
    private SubscriptionPlanEntity premiumPlan;

    private SubscriptionEntity activeSub;
    private SubscriptionEntity companySub;

    private Authentication candidateAuth;
    private Authentication companyOwnerAuth;
    private Authentication attackerAuth;

    @BeforeEach
    void setUp() {
        lifecycleManager = new SubscriptionLifecycleManagerImpl(
                subscriptionRepository,
                planRepository,
                lifecycleService,
                transitionPolicy,
                cancellationRepository,
                eventRepository
        );
        ReflectionTestUtils.setField(lifecycleManager, "recoveryCaseRepository", recoveryCaseRepository);
        ReflectionTestUtils.setField(lifecycleManager, "entitlementProvisioningService", entitlementProvisioningService);
        ReflectionTestUtils.setField(lifecycleManager, "notificationService", notificationService);

        lifecycleController = new SubscriptionLifecycleCustomerController(lifecycleManager, billingOwnershipGuard);

        planChangeService = new SubscriptionPlanChangeServiceImpl(
                subscriptionRepository,
                planRepository,
                planChangeOperationRepository,
                paymentTransactionRepository,
                invoiceRepository,
                auditLogRepository,
                pricingEngineService,
                prorationCalculator,
                billingOwnershipGuard
        );

        planChangeController = new SubscriptionPlanChangeController(planChangeService);
        ReflectionTestUtils.setField(planChangeController, "subscriptionRepository", subscriptionRepository);
        ReflectionTestUtils.setField(planChangeController, "planRepository", planRepository);
        ReflectionTestUtils.setField(planChangeController, "ownershipGuard", billingOwnershipGuard);

        dunningCustomerController = new DunningCustomerController(
                recoveryService,
                recoveryAttemptRepository,
                billingAccountRepository,
                subscriptionRepository,
                billingOwnershipGuard
        );

        // Setup domain users
        candidateUser = User.builder()
                .id(101L)
                .firstName("Candidate")
                .lastName("User")
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        companyOwnerUser = User.builder()
                .id(201L)
                .firstName("Owner")
                .lastName("User")
                .email("owner@techcorp.com")
                .role(Role.COMPANY_OWNER)
                .build();

        attackerUser = User.builder()
                .id(999L)
                .firstName("Attacker")
                .lastName("User")
                .email("attacker@badactor.com")
                .role(Role.USER)
                .build();

        candidateAuth = new UsernamePasswordAuthenticationToken(
                candidateUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        companyOwnerAuth = new UsernamePasswordAuthenticationToken(
                companyOwnerUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER"))
        );
        attackerAuth = new UsernamePasswordAuthenticationToken(
                attackerUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        doReturn(candidateUser).when(billingOwnershipGuard).resolvePrincipal(candidateAuth);
        doReturn(companyOwnerUser).when(billingOwnershipGuard).resolvePrincipal(companyOwnerAuth);
        doReturn(attackerUser).when(billingOwnershipGuard).resolvePrincipal(attackerAuth);

        // Setup Accounts
        candidateAccount = BillingAccountEntity.builder()
                .id(1001L)
                .userId(101L)
                .accountType(BillingAccountType.INDIVIDUAL)
                .currency("INR")
                .build();

        companyAccount = BillingAccountEntity.builder()
                .id(2001L)
                .companyId(501L)
                .accountType(BillingAccountType.COMPANY)
                .currency("INR")
                .build();

        when(billingAccountRepository.findById(1001L)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findById(2001L)).thenReturn(Optional.of(companyAccount));
        when(billingAccountRepository.findByUserId(101L)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findByCompanyId(501L)).thenReturn(Optional.of(companyAccount));

        // Setup Plans
        basicPlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .code("CANDIDATE_FREE")
                .name("Free Member")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(BigDecimal.ZERO)
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .featuresJson("[\"Basic Applications\", \"Public Profile\"]")
                .build();

        proPlan = SubscriptionPlanEntity.builder()
                .id(20L)
                .code("CANDIDATE_PRO_MONTHLY")
                .name("Pro Candidate Monthly")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(new BigDecimal("1590.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .featuresJson("[\"Unlimited Recruiter Messaging\", \"AI Resume Insights\", \"5x Profile Views\"]")
                .build();

        premiumPlan = SubscriptionPlanEntity.builder()
                .id(30L)
                .code("CANDIDATE_PREMIUM_ANNUAL")
                .name("Premium Candidate Annual")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(new BigDecimal("15264.00"))
                .currency("INR")
                .billingInterval(BillingInterval.ANNUAL)
                .featuresJson("[\"All Pro Features\", \"Dedicated Career Coach\", \"Direct Hiring Manager Intro\"]")
                .build();

        when(planRepository.findById(10L)).thenReturn(Optional.of(basicPlan));
        when(planRepository.findById(20L)).thenReturn(Optional.of(proPlan));
        when(planRepository.findById(30L)).thenReturn(Optional.of(premiumPlan));
        when(planRepository.findByAudienceAndStatus(PlanAudience.INDIVIDUAL_USER, PlanStatus.ACTIVE))
                .thenReturn(List.of(basicPlan, proPlan, premiumPlan));

        // Setup Active Subscriptions
        LocalDateTime now = LocalDateTime.now();
        activeSub = SubscriptionEntity.builder()
                .id(5001L)
                .userId(101L)
                .billingAccountId(1001L)
                .planId(20L)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(new BigDecimal("1590.00"))
                .currency("INR")
                .startDate(now.minusMonths(1))
                .currentPeriodStart(now.minusDays(10))
                .currentPeriodEnd(now.plusDays(20))
                .renewalDate(now.plusDays(20))
                .nextBillingDate(now.plusDays(20))
                .autoRenew(true)
                .subscriberType(PlanAudience.INDIVIDUAL_USER)
                .build();

        companySub = SubscriptionEntity.builder()
                .id(6001L)
                .companyId(501L)
                .billingAccountId(2001L)
                .planId(30L)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.ANNUAL)
                .currentPrice(new BigDecimal("15264.00"))
                .currency("INR")
                .startDate(now.minusMonths(3))
                .currentPeriodStart(now.minusMonths(3))
                .currentPeriodEnd(now.plusMonths(9))
                .renewalDate(now.plusMonths(9))
                .nextBillingDate(now.plusMonths(9))
                .autoRenew(true)
                .subscriberType(PlanAudience.COMPANY)
                .intervalCount(5)
                .build();

        when(subscriptionRepository.findById(5001L)).thenReturn(Optional.of(activeSub));
        when(subscriptionRepository.findById(6001L)).thenReturn(Optional.of(companySub));
        when(subscriptionRepository.findByUserId(101L)).thenReturn(List.of(activeSub));
        when(subscriptionRepository.findByCompanyId(501L)).thenReturn(List.of(companySub));
        when(subscriptionRepository.findActiveByBillingAccountId(1001L)).thenReturn(Optional.of(activeSub));
        when(subscriptionRepository.findActiveByBillingAccountId(2001L)).thenReturn(Optional.of(companySub));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        when(planChangeOperationRepository.save(any(PlanChangeOperationEntity.class))).thenAnswer(i -> {
            PlanChangeOperationEntity op = i.getArgument(0);
            if (op.getId() == null) {
                op.setId(555L);
            }
            return op;
        });

        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(i -> {
            InvoiceEntity inv = i.getArgument(0);
            if (inv.getId() == null) {
                inv.setId(888L);
            }
            return inv;
        });
    }

    @Test
    @DisplayName("Cancellation rejects conflicting company identifiers before authorization or state changes")
    void shouldRejectConflictingCancellationCompanyIdentifiers() {
        CancellationRequestDto request = CancellationRequestDto.builder()
                .companyId(502L)
                .idempotencyKey("cancel-company-conflict-001")
                .build();

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () ->
                lifecycleController.cancelSubscription(501L, "cancel-company-conflict-001", request, companyOwnerAuth));

        assertThat(exception.getMessage()).contains("companyId must match");
        verifyNoInteractions(subscriptionRepository, cancellationRepository, eventRepository);
    }

    // =========================================================================
    // Scenario A: View an Active Subscription
    // =========================================================================
    @Test
    @DisplayName("Scenario A: Customer views their active subscription with authoritative details")
    void scenarioA_viewActiveSubscription() {
        ResponseEntity<ApiResponse<CustomerLifecycleSummaryDto>> response =
                lifecycleController.getCurrentLifecycle(null, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();

        CustomerLifecycleSummaryDto dto = response.getBody().getData();
        assertThat(dto).isNotNull();
        assertThat(dto.getSubscriptionId()).isEqualTo(5001L);
        assertThat(dto.getStatus()).isEqualTo("ACTIVE");
        assertThat(dto.getPlanName()).isEqualTo("Pro Candidate Monthly");
        assertThat(dto.getCurrentPrice()).isEqualByComparingTo("1590.00");
        assertThat(dto.getCurrency()).isEqualTo("INR");
        assertThat(dto.getBillingInterval()).isEqualTo("MONTHLY");
        assertThat(dto.getAutoRenew()).isTrue();
        assertThat(dto.isCancelScheduled()).isFalse();
        assertThat(dto.isCanCancel()).isTrue();
        assertThat(dto.isCanReverseCancellation()).isFalse();
        assertThat(dto.getFeatures()).isNotEmpty();
        assertThat(dto.getFeatures()).contains("Unlimited Recruiter Messaging");
    }

    // =========================================================================
    // Scenario B: Upgrade a Subscription
    // =========================================================================
    @Test
    @DisplayName("Scenario B: Customer previews and confirms an authoritative plan upgrade")
    void scenarioB_upgradeSubscription() {
        // 1. Preview
        ProrationCalculationResult mockCalc = ProrationCalculationResult.builder()
                .currentPlanPrice(new BigDecimal("1590.00"))
                .targetPlanPrice(new BigDecimal("15264.00"))
                .currency("INR")
                .changeType(PlanChangeType.UPGRADE)
                .timing(PlanChangeTiming.IMMEDIATE)
                .currentPeriodStart(activeSub.getCurrentPeriodStart())
                .currentPeriodEnd(activeSub.getCurrentPeriodEnd())
                .effectiveDate(LocalDateTime.now())
                .proratedUnusedAmount(new BigDecimal("1060.00"))
                .proratedChargeAmount(new BigDecimal("15264.00"))
                .netAmountDue(new BigDecimal("14204.00"))
                .creditAmount(BigDecimal.ZERO)
                .paymentRequired(true)
                .build();

        when(prorationCalculator.calculate(any(), any(), any(), any(), any(), any()))
                .thenReturn(mockCalc);

        PlanChangePreviewRequest previewReq = PlanChangePreviewRequest.builder()
                .targetPlanId(30L)
                .timing(PlanChangeTiming.IMMEDIATE)
                .build();

        ResponseEntity<Map<String, Object>> previewResp =
                planChangeController.previewPlanChange(5001L, previewReq, candidateAuth);

        assertThat(previewResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        PlanChangePreviewDto preview = (PlanChangePreviewDto) previewResp.getBody().get("preview");
        assertThat(preview).isNotNull();
        assertThat(preview.getChangeType()).isEqualTo(PlanChangeType.UPGRADE);
        assertThat(preview.getProratedUnusedAmount()).isEqualByComparingTo("1060.00");
        assertThat(preview.getNetAmountDue()).isEqualByComparingTo("14204.00");

        // 2. Confirm upgrade
        ConfirmPlanChangeRequest confirmReq = ConfirmPlanChangeRequest.builder()
                .targetPlanId(30L)
                .timing(PlanChangeTiming.IMMEDIATE)
                .providerPaymentId("pay_upgrade_test_123")
                .idempotencyKey("idemp-upg-001")
                .build();

        when(paymentTransactionRepository.save(any())).thenAnswer(i -> {
            PaymentTransactionEntity tx = i.getArgument(0);
            tx.setId(777L);
            return tx;
        });

        ResponseEntity<Map<String, Object>> confirmResp =
                planChangeController.confirmPlanChange(5001L, confirmReq, candidateAuth);

        assertThat(confirmResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        PlanChangeResultDto result = (PlanChangeResultDto) confirmResp.getBody().get("result");
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(PlanChangeStatus.COMPLETED);
        assertThat(result.getTargetPlanId()).isEqualTo(30L);
    }

    // =========================================================================
    // Scenario C: Downgrade a Subscription
    // =========================================================================
    @Test
    @DisplayName("Scenario C: Customer requests downgrade scheduled at next renewal cycle")
    void scenarioC_downgradeSubscription() {
        ProrationCalculationResult mockCalc = ProrationCalculationResult.builder()
                .currentPlanPrice(new BigDecimal("1590.00"))
                .targetPlanPrice(BigDecimal.ZERO)
                .currency("INR")
                .changeType(PlanChangeType.DOWNGRADE)
                .timing(PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                .currentPeriodStart(activeSub.getCurrentPeriodStart())
                .currentPeriodEnd(activeSub.getCurrentPeriodEnd())
                .effectiveDate(activeSub.getCurrentPeriodEnd())
                .proratedUnusedAmount(BigDecimal.ZERO)
                .proratedChargeAmount(BigDecimal.ZERO)
                .netAmountDue(BigDecimal.ZERO)
                .creditAmount(BigDecimal.ZERO)
                .paymentRequired(false)
                .build();

        when(prorationCalculator.calculate(any(), any(), any(), any(), any(), any()))
                .thenReturn(mockCalc);

        PlanChangePreviewRequest previewReq = PlanChangePreviewRequest.builder()
                .targetPlanId(10L)
                .timing(PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                .build();

        ResponseEntity<Map<String, Object>> previewResp =
                planChangeController.previewPlanChange(5001L, previewReq, candidateAuth);

        assertThat(previewResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        PlanChangePreviewDto preview = (PlanChangePreviewDto) previewResp.getBody().get("preview");
        assertThat(preview.getChangeType()).isEqualTo(PlanChangeType.DOWNGRADE);
        assertThat(preview.getTiming()).isEqualTo(PlanChangeTiming.SCHEDULED_AT_RENEWAL);

        // Confirm scheduled downgrade
        ConfirmPlanChangeRequest confirmReq = ConfirmPlanChangeRequest.builder()
                .targetPlanId(10L)
                .timing(PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                .idempotencyKey("idemp-down-001")
                .build();

        ResponseEntity<Map<String, Object>> confirmResp =
                planChangeController.confirmPlanChange(5001L, confirmReq, candidateAuth);

        assertThat(confirmResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        PlanChangeResultDto result = (PlanChangeResultDto) confirmResp.getBody().get("result");
        assertThat(result.getStatus()).isEqualTo(PlanChangeStatus.SCHEDULED);
        assertThat(activeSub.getPendingPlanId()).isEqualTo(10L);
    }

    // =========================================================================
    // Scenario D: Cancel at Period End
    // =========================================================================
    @Test
    @DisplayName("Scenario D: Customer reviews cancellation policy and schedules cancellation at period end")
    void scenarioD_cancelAtPeriodEnd() {
        // 1. Preview Cancellation
        ResponseEntity<ApiResponse<CancellationPreviewDto>> previewResp =
                lifecycleController.previewCancellation(null, candidateAuth);

        assertThat(previewResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        CancellationPreviewDto preview = previewResp.getBody().getData();
        assertThat(preview).isNotNull();
        assertThat(preview.getCancellationTiming()).isEqualTo("END_OF_PERIOD");
        assertThat(preview.isCanReverse()).isTrue();
        assertThat(preview.getEffectiveDate()).isEqualTo(activeSub.getCurrentPeriodEnd());
        assertThat(preview.getPolicySummary()).contains("Pro Candidate Monthly");

        // 2. Execute Cancellation
        CancellationRequestDto cancelReq = CancellationRequestDto.builder()
                .immediate(false)
                .reason("Too expensive")
                .feedback("Looking for more AI features.")
                .build();

        ResponseEntity<ApiResponse<CancellationResponseDto>> cancelResp =
                lifecycleController.cancelSubscription(null, "test-cancel-personal-001", cancelReq, candidateAuth);

        assertThat(cancelResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(activeSub.getStatus()).isEqualTo(SubscriptionStatus.CANCEL_SCHEDULED);
        assertThat(activeSub.getAutoRenew()).isFalse();
        assertThat(activeSub.getScheduledCancellationAt()).isEqualTo(activeSub.getCurrentPeriodEnd());

        verify(cancellationRepository, times(1)).save(any(SubscriptionCancellationEntity.class));
        verify(eventRepository, times(1)).save(any(SubscriptionLifecycleEventEntity.class));
    }

    // =========================================================================
    // Scenario E: Reverse Cancellation
    // =========================================================================
    @Test
    @DisplayName("Scenario E: Customer reverses scheduled cancellation before effective date")
    void scenarioE_reverseCancellation() {
        // Set subscription to CANCEL_SCHEDULED
        activeSub.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
        activeSub.setAutoRenew(false);
        activeSub.setScheduledCancellationAt(LocalDateTime.now().plusDays(15));

        SubscriptionCancellationEntity cancelRecord = SubscriptionCancellationEntity.builder()
                .id(901L)
                .subscriptionId(activeSub.getId())
                .status(CancellationStatus.SCHEDULED)
                .build();

        when(cancellationRepository.findFirstBySubscriptionIdAndStatusOrderByCreatedAtDesc(
                eq(5001L), eq(CancellationStatus.SCHEDULED)))
                .thenReturn(Optional.of(cancelRecord));

        ResponseEntity<ApiResponse<CancellationReversalResponseDto>> reversalResp =
                lifecycleController.reverseCancellation(null, candidateAuth);

        assertThat(reversalResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(activeSub.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(activeSub.getAutoRenew()).isTrue();
        assertThat(activeSub.getScheduledCancellationAt()).isNull();

        assertThat(cancelRecord.getStatus()).isEqualTo(CancellationStatus.REVOKED);
        verify(cancellationRepository).save(cancelRecord);
    }

    // =========================================================================
    // Scenario F: Recover a Past-Due Subscription
    // =========================================================================
    @Test
    @DisplayName("Scenario F: Customer inspects active recovery case and safely triggers payment retry")
    void scenarioF_recoverPastDueSubscription() {
        activeSub.setStatus(SubscriptionStatus.IN_GRACE_PERIOD);

        PaymentRecoveryCaseEntity recoveryCase = PaymentRecoveryCaseEntity.builder()
                .id(888L)
                .recoveryCaseRef("REC-888")
                .subscriptionId(activeSub.getId())
                .customerId(candidateUser.getId())
                .status(RecoveryStatus.GRACE_PERIOD)
                .amount(new BigDecimal("1590.00"))
                .currency("INR")
                .attemptCount(1)
                .build();

        CustomerRecoverySummaryDto summary = CustomerRecoverySummaryDto.builder()
                .hasActiveRecoveryCase(true)
                .recoveryCaseId(888L)
                .recoveryCaseRef("REC-888")
                .status("GRACE_PERIOD")
                .amount(new BigDecimal("1590.00"))
                .currency("INR")
                .attemptCount(1)
                .build();

        when(recoveryService.getCustomerSummary(5001L, 101L)).thenReturn(summary);
        when(recoveryService.getCaseById(888L)).thenReturn(recoveryCase);
        when(recoveryService.customerRetry(eq(888L), eq(101L), anyString())).thenReturn(recoveryCase);

        // 1. Fetch active recovery summary
        ResponseEntity<ApiResponse<CustomerRecoverySummaryDto>> summaryResp =
                dunningCustomerController.getActiveRecoveryCase(candidateAuth);

        assertThat(summaryResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summaryResp.getBody().getData().isHasActiveRecoveryCase()).isTrue();
        assertThat(summaryResp.getBody().getData().getRecoveryCaseId()).isEqualTo(888L);

        // 2. Retry payment
        ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> retryResp =
                dunningCustomerController.retryRecoveryCase(888L, null, candidateAuth);

        assertThat(retryResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(recoveryService, times(1)).customerRetry(eq(888L), eq(101L), anyString());
    }

    // =========================================================================
    // Scenario G: Cross-Tenant Attack Defense
    // =========================================================================
    @Test
    @DisplayName("Scenario G: Attacker attempting to access or mutate other customer's subscription is rejected")
    void scenarioG_crossTenantAttackPrevention() {
        doThrow(new AccessDeniedException("Access denied: You do not have permission for company 501"))
                .when(billingOwnershipGuard).assertCompanyBillingPermission(eq(attackerAuth), eq(501L), any());

        // Attacker attempts to fetch Company 501's subscription overview
        assertThrows(AccessDeniedException.class, () -> {
            lifecycleController.getCurrentLifecycle(501L, attackerAuth);
        });

        // Attacker attempts to cancel Company 501's subscription
        CancellationRequestDto badReq = CancellationRequestDto.builder()
                .companyId(501L)
                .immediate(true)
                .build();
        assertThrows(AccessDeniedException.class, () -> {
            lifecycleController.cancelSubscription(501L, "test-cancel-company-001", badReq, attackerAuth);
        });

        // Attacker attempts to preview plan change for candidate's subscription 5001
        doThrow(new AccessDeniedException("Access denied: You do not own subscription 5001"))
                .when(billingOwnershipGuard).verifySubscriptionAccess(activeSub);

        PlanChangePreviewRequest badChangeReq = PlanChangePreviewRequest.builder()
                .targetPlanId(30L)
                .build();

        assertThrows(AccessDeniedException.class, () -> {
            planChangeController.previewPlanChange(5001L, badChangeReq, attackerAuth);
        });
    }

    // =========================================================================
    // Scenario H: Concurrent Lifecycle Changes and Idempotency Defense
    // =========================================================================
    @Test
    @DisplayName("Scenario H: Duplicate plan change submissions with identical idempotencyKey return existing operation safely")
    void scenarioH_duplicateSubmissionIdempotency() {
        PlanChangeOperationEntity existingOp = PlanChangeOperationEntity.builder()
                .id(444L)
                .operationKey("op-existing-123")
                .idempotencyKey("idemp-duplicate-test")
                .subscriptionId(5001L)
                .previousPlanId(20L)
                .targetPlanId(30L)
                .status(PlanChangeStatus.COMPLETED)
                .changeType(PlanChangeType.UPGRADE)
                .changeTiming(PlanChangeTiming.IMMEDIATE)
                .netAmountDue(new BigDecimal("14204.00"))
                .build();

        when(planChangeOperationRepository.findByIdempotencyKey("idemp-duplicate-test"))
                .thenReturn(Optional.of(existingOp));

        ConfirmPlanChangeRequest req = ConfirmPlanChangeRequest.builder()
                .targetPlanId(30L)
                .idempotencyKey("idemp-duplicate-test")
                .build();

        ResponseEntity<Map<String, Object>> resp =
                planChangeController.confirmPlanChange(5001L, req, candidateAuth);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        PlanChangeResultDto result = (PlanChangeResultDto) resp.getBody().get("result");
        assertThat(result).isNotNull();
        assertThat(result.getOperationKey()).isEqualTo("op-existing-123");
        assertThat(result.getStatus()).isEqualTo(PlanChangeStatus.COMPLETED);

        // Verify zero new transactions created
        verify(paymentTransactionRepository, never()).save(any());
    }

    // =========================================================================
    // Additional Test: Eligible Plans Discovery
    // =========================================================================
    @Test
    @DisplayName("Eligible Plans: Correctly marks current plan and classifies alternatives as UPGRADE / DOWNGRADE")
    void eligiblePlans_discoveryAndClassification() {
        ResponseEntity<Map<String, Object>> resp =
                planChangeController.getEligiblePlans(5001L, candidateAuth);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<EligiblePlanDto> plans = (List<EligiblePlanDto>) resp.getBody().get("eligiblePlans");
        assertThat(plans).hasSize(3);

        EligiblePlanDto cur = plans.stream().filter(EligiblePlanDto::isCurrent).findFirst().orElseThrow();
        assertThat(cur.getPlanId()).isEqualTo(20L);
        assertThat(cur.getChangeType()).isEqualTo(PlanChangeType.SAME_TIER_CROSSGRADE);

        EligiblePlanDto upg = plans.stream().filter(p -> p.getPlanId().equals(30L)).findFirst().orElseThrow();
        assertThat(upg.getChangeType()).isEqualTo(PlanChangeType.UPGRADE);
        assertThat(upg.getPriceDifference()).isGreaterThan(BigDecimal.ZERO);

        EligiblePlanDto down = plans.stream().filter(p -> p.getPlanId().equals(10L)).findFirst().orElseThrow();
        assertThat(down.getChangeType()).isEqualTo(PlanChangeType.DOWNGRADE);
        assertThat(down.getPriceDifference()).isLessThan(BigDecimal.ZERO);
    }

    // =========================================================================
    // Additional Test: Authorized Company Subscription Management
    // =========================================================================
    @Test
    @DisplayName("Company Subscription: Authorized company owner retrieves organization subscription with seats")
    void companySubscription_retrievalByOwner() {
        ResponseEntity<ApiResponse<CustomerLifecycleSummaryDto>> resp =
                lifecycleController.getCurrentLifecycle(501L, companyOwnerAuth);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        CustomerLifecycleSummaryDto dto = resp.getBody().getData();
        assertThat(dto.getSubscriptionId()).isEqualTo(6001L);
        assertThat(dto.getSubscriberType()).isEqualTo("COMPANY");
        assertThat(dto.getCompanyId()).isEqualTo(501L);
        assertThat(dto.getSeatCount()).isEqualTo(5);
        assertThat(dto.getMaxSeats()).isEqualTo(50);
        assertThat(dto.getBillingInterval()).isEqualTo("ANNUAL");
    }

    // =========================================================================
    // Additional Test: State-Based Resumption Behavior
    // =========================================================================
    @Test
    @DisplayName("Resume Subscription: Resumes CANCEL_SCHEDULED, but rejects PAST_DUE directing to recovery")
    void resumeSubscription_handlesLifecycleStatesAppropriately() {
        // 1. CANCEL_SCHEDULED -> resumes cleanly
        activeSub.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
        SubscriptionCancellationEntity rec = SubscriptionCancellationEntity.builder()
                .id(77L)
                .subscriptionId(5001L)
                .status(CancellationStatus.SCHEDULED)
                .build();
        when(cancellationRepository.findFirstBySubscriptionIdAndStatusOrderByCreatedAtDesc(
                eq(5001L), eq(CancellationStatus.SCHEDULED)))
                .thenReturn(Optional.of(rec));

        ResponseEntity<ApiResponse<CancellationReversalResponseDto>> resumeResp =
                lifecycleController.resumeSubscription(null, candidateAuth);
        assertThat(resumeResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(activeSub.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);

        // 2. PAST_DUE -> throws IllegalStateException requiring recovery
        activeSub.setStatus(SubscriptionStatus.PAST_DUE);
        assertThrows(IllegalStateException.class, () -> {
            lifecycleController.resumeSubscription(null, candidateAuth);
        });
    }
}

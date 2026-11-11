package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.entitlement.EntitlementStatus;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementEntity;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.lifecycle.SubscriptionLifecycleEventEntity;
import com.hyrrapp.modules.billing.lifecycle.SubscriptionLifecycleEventRepository;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditSubscriptionRedemptionEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditSubscriptionRedemptionRepository;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditSubscriptionRedemptionServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HirrCreditSubscriptionRedemptionServiceTest {

    @Mock
    private HirrCreditSubscriptionRedemptionRepository redemptionRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private HirrCreditPricingPolicyService pricingPolicyService;

    @Mock
    private HirrCreditReservationService reservationService;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionEntitlementRepository subscriptionEntitlementRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private EntitlementProvisioningService entitlementProvisioningService;

    @Mock
    private SubscriptionLifecycleEventRepository lifecycleEventRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private HirrCreditSubscriptionRedemptionServiceImpl redemptionService;

    private Authentication candidateUserAuth;
    private Authentication company100AdminAuth;
    private Authentication company200AdminAuth;

    private HirrCreditAccountPositionEntity candidateWallet;
    private HirrCreditAccountPositionEntity company100Wallet;

    private SubscriptionPlanEntity starterIndividualPlan;
    private SubscriptionPlanEntity proIndividualPlan;
    private SubscriptionPlanEntity enterpriseCompanyPlan;

    @BeforeEach
    void setUp() {
        UserPrincipal candidatePrincipal = UserPrincipal.builder()
                .id(50L)
                .email("candidate@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        candidateUserAuth = new UsernamePasswordAuthenticationToken(candidatePrincipal, null, candidatePrincipal.getAuthorities());

        UserPrincipal comp100Principal = UserPrincipal.builder()
                .id(10L)
                .email("admin@company100.com")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
        company100AdminAuth = new UsernamePasswordAuthenticationToken(comp100Principal, null, comp100Principal.getAuthorities());

        UserPrincipal comp200Principal = UserPrincipal.builder()
                .id(20L)
                .email("admin@company200.com")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
        company200AdminAuth = new UsernamePasswordAuthenticationToken(comp200Principal, null, comp200Principal.getAuthorities());

        candidateWallet = HirrCreditAccountPositionEntity.builder()
                .id(500L)
                .accountReference("HCW-USER-50")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(50L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .frozenForFraud(false)
                .availableCredits(new BigDecimal("1000.00"))
                .reservedCredits(BigDecimal.ZERO)
                .pendingCredits(BigDecimal.ZERO)
                .build();

        company100Wallet = HirrCreditAccountPositionEntity.builder()
                .id(600L)
                .accountReference("HCW-COMP-100")
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(100L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .frozenForFraud(false)
                .availableCredits(new BigDecimal("5000.00"))
                .reservedCredits(BigDecimal.ZERO)
                .pendingCredits(BigDecimal.ZERO)
                .build();

        starterIndividualPlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("IND_STARTER_MONTHLY")
                .name("Individual Starter")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("499.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .activeVersionId(11L)
                .build();

        proIndividualPlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .code("IND_PRO_MONTHLY")
                .name("Individual Pro")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("999.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .activeVersionId(22L)
                .build();

        enterpriseCompanyPlan = SubscriptionPlanEntity.builder()
                .id(3L)
                .code("COMP_ENTERPRISE_ANNUAL")
                .name("Company Enterprise Annual")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.ANNUAL)
                .price(new BigDecimal("49999.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .activeVersionId(33L)
                .build();
    }

    // =========================================================================
    // 1. Eligible Plan Listing & Preview Tests
    // =========================================================================

    @Test
    @DisplayName("Should list eligible subscription plans with authoritative Module 65 credit pricing")
    void shouldListRedeemableSubscriptionPlans() {
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of());
        when(subscriptionPlanRepository.findByAudienceAndStatus(PlanAudience.INDIVIDUAL_USER, PlanStatus.ACTIVE))
                .thenReturn(List.of(proIndividualPlan));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-PREVIEW-1")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("SUB_PRO_POLICY")
                .policyVersion(1)
                .unitCreditPrice(new BigDecimal("500.00"))
                .discountCreditAmount(new BigDecimal("50.00"))
                .totalCreditRequirement(new BigDecimal("450.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        List<CreditRedeemableSubscriptionPlanDto> plans = redemptionService.listRedeemableSubscriptionPlans(null, candidateUserAuth);

        assertThat(plans).hasSize(1);
        CreditRedeemableSubscriptionPlanDto dto = plans.get(0);
        assertThat(dto.getPlanCode()).isEqualTo("IND_PRO_MONTHLY");
        assertThat(dto.isCreditRedemptionEnabled()).isTrue();
        assertThat(dto.isEligibleForAccount()).isTrue();
        assertThat(dto.getCreditsRequired()).isEqualByComparingTo("450.00");
        assertThat(dto.isSufficientCredits()).isTrue();
    }

    @Test
    @DisplayName("Should preview subscription credit redemption without reserving or deducting credits")
    void shouldPreviewSubscriptionRedemptionWithoutReservingCredits() {
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(subscriptionPlanRepository.findByCodeIgnoreCase("IND_PRO_MONTHLY"))
                .thenReturn(Optional.of(proIndividualPlan));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of());

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-PREV-2")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("SUB_PRO_POLICY")
                .policyVersion(2)
                .unitCreditPrice(new BigDecimal("400.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("400.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        PreviewSubscriptionCreditRedemptionRequest req = PreviewSubscriptionCreditRedemptionRequest.builder()
                .planCode("IND_PRO_MONTHLY")
                .operationType(SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION)
                .build();

        SubscriptionCreditRedemptionPreviewDto preview = redemptionService.previewSubscriptionRedemption(req, candidateUserAuth);

        assertThat(preview.isEligible()).isTrue();
        assertThat(preview.getTotalCreditsRequired()).isEqualByComparingTo("400.00");
        assertThat(preview.getProjectedAvailableCreditsAfter()).isEqualByComparingTo("600.00");
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    // =========================================================================
    // 2. End-to-End Redemption Tests (NEW_SUBSCRIPTION, UPGRADE, RENEWAL)
    // =========================================================================

    @Test
    @DisplayName("Should execute NEW_SUBSCRIPTION credit redemption, consume credits, and provision entitlements")
    void shouldExecuteNewSubscriptionRedemptionEndToEnd() {
        when(redemptionRepository.findWithLockByIdempotencyKey("IDEMP-NEW-SUB-1")).thenReturn(Optional.empty());
        when(subscriptionPlanRepository.findByCodeIgnoreCase("IND_PRO_MONTHLY")).thenReturn(Optional.of(proIndividualPlan));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L)).thenReturn(List.of());
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-AUTH-900")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("SUB_PRO_POLICY")
                .policyVersion(1)
                .unitCreditPrice(new BigDecimal("400.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("400.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        CreditReservationDto reservationDto = CreditReservationDto.builder()
                .id(800L)
                .reservationReference("HCR-800")
                .accountPositionId(500L)
                .reservedCreditAmount(new BigDecimal("400.00"))
                .remainingReservedAmount(new BigDecimal("400.00"))
                .reservationState(CreditReservationState.RESERVED)
                .build();
        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateUserAuth)))
                .thenReturn(reservationDto);

        when(redemptionRepository.save(any(HirrCreditSubscriptionRedemptionEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditSubscriptionRedemptionEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(700L);
                    return e;
                });

        BillingAccountEntity billingAccount = BillingAccountEntity.builder()
                .id(300L)
                .accountNumber("BA-IND-50")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(50L)
                .status(BillingAccountStatus.ACTIVE)
                .build();
        when(billingAccountRepository.findByUserIdAndAccountType(50L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(billingAccount));

        when(subscriptionRepository.save(any(SubscriptionEntity.class)))
                .thenAnswer(inv -> {
                    SubscriptionEntity s = inv.getArgument(0);
                    if (s.getId() == null) s.setId(400L);
                    return s;
                });
        when(subscriptionRepository.findById(400L)).thenReturn(Optional.of(SubscriptionEntity.builder()
                .id(400L)
                .status(SubscriptionStatus.ACTIVE)
                .build()));

        SubscriptionEntitlementEntity ent1 = SubscriptionEntitlementEntity.builder()
                .id(1L)
                .subscriptionId(400L)
                .featureCode("AI_RESUME_REVIEW")
                .featureName("AI Resume Review")
                .status(EntitlementStatus.ACTIVE)
                .build();
        when(entitlementProvisioningService.provisionForSubscription(any(SubscriptionEntity.class), any()))
                .thenReturn(List.of(ent1));
        when(subscriptionEntitlementRepository.findBySubscriptionIdAndStatus(400L, EntitlementStatus.ACTIVE))
                .thenReturn(List.of(ent1));

        CreditConsumptionResultDto consumptionResult = CreditConsumptionResultDto.builder()
                .reservationReference("HCR-800")
                .consumptionLedgerTxReference("HCTX-950")
                .consumedCreditAmount(new BigDecimal("400.00"))
                .walletAvailableCreditsAfter(new BigDecimal("600.00"))
                .build();
        when(reservationService.consumeReservation(any(), eq(candidateUserAuth))).thenReturn(consumptionResult);

        SubmitSubscriptionCreditRedemptionRequest req = SubmitSubscriptionCreditRedemptionRequest.builder()
                .planCode("IND_PRO_MONTHLY")
                .operationType(SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION)
                .clientAssertedCredits(new BigDecimal("400.00"))
                .idempotencyKey("IDEMP-NEW-SUB-1")
                .build();

        SubscriptionCreditRedemptionResultDto result = redemptionService.redeemSubscriptionPlan(req, candidateUserAuth);

        assertThat(result.getRedemptionStatus()).isEqualTo(SubscriptionRedemptionStatus.COMPLETED);
        assertThat(result.getActivatedSubscriptionId()).isEqualTo(400L);
        assertThat(result.getSubscriptionStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(result.getEntitlementsProvisionedCount()).isEqualTo(1);
        assertThat(result.getReservationReference()).isEqualTo("HCR-800");
        assertThat(result.getConsumptionTxReference()).isEqualTo("HCTX-950");
        assertThat(result.getCreditsRequired()).isEqualByComparingTo("400.00");

        verify(entitlementProvisioningService).provisionForSubscription(any(SubscriptionEntity.class), any());
        verify(lifecycleEventRepository).save(any(SubscriptionLifecycleEventEntity.class));
    }

    @Test
    @DisplayName("Should execute UPGRADE credit redemption from lower-tier active subscription and reprovision entitlements")
    void shouldExecuteUpgradeSubscriptionRedemption() {
        when(redemptionRepository.findWithLockByIdempotencyKey("IDEMP-UPG-1")).thenReturn(Optional.empty());
        when(subscriptionPlanRepository.findByCodeIgnoreCase("IND_PRO_MONTHLY")).thenReturn(Optional.of(proIndividualPlan));
        when(subscriptionPlanRepository.findById(1L)).thenReturn(Optional.of(starterIndividualPlan));

        SubscriptionEntity existingStarterSub = SubscriptionEntity.builder()
                .id(401L)
                .billingAccountId(300L)
                .userId(50L)
                .planId(1L)
                .planVersionId(11L)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(new BigDecimal("499.00"))
                .currency("INR")
                .build();
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(existingStarterSub));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-UPG-901")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("SUB_PRO_POLICY")
                .policyVersion(1)
                .unitCreditPrice(new BigDecimal("350.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("350.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateUserAuth)))
                .thenReturn(CreditReservationDto.builder()
                        .id(801L)
                        .reservationReference("HCR-801")
                        .accountPositionId(500L)
                        .reservedCreditAmount(new BigDecimal("350.00"))
                        .reservationState(CreditReservationState.RESERVED)
                        .build());

        when(redemptionRepository.save(any(HirrCreditSubscriptionRedemptionEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditSubscriptionRedemptionEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(701L);
                    return e;
                });

        BillingAccountEntity billingAccount = BillingAccountEntity.builder()
                .id(300L)
                .accountNumber("BA-IND-50")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(50L)
                .status(BillingAccountStatus.ACTIVE)
                .build();
        when(billingAccountRepository.findByUserIdAndAccountType(50L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(billingAccount));

        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(subscriptionRepository.findById(401L)).thenReturn(Optional.of(existingStarterSub));

        SubscriptionEntitlementEntity upgradedEnt = SubscriptionEntitlementEntity.builder()
                .id(2L)
                .subscriptionId(401L)
                .featureCode("PRO_FEATURE")
                .featureName("Pro Feature")
                .status(EntitlementStatus.ACTIVE)
                .build();
        when(subscriptionEntitlementRepository.findBySubscriptionIdAndStatus(401L, EntitlementStatus.ACTIVE))
                .thenReturn(List.of(upgradedEnt));

        when(reservationService.consumeReservation(any(), eq(candidateUserAuth)))
                .thenReturn(CreditConsumptionResultDto.builder()
                        .reservationReference("HCR-801")
                        .consumptionLedgerTxReference("HCTX-951")
                        .consumedCreditAmount(new BigDecimal("350.00"))
                        .walletAvailableCreditsAfter(new BigDecimal("650.00"))
                        .build());

        SubmitSubscriptionCreditRedemptionRequest req = SubmitSubscriptionCreditRedemptionRequest.builder()
                .planCode("IND_PRO_MONTHLY")
                .operationType(SubscriptionRedemptionOperationType.UPGRADE)
                .idempotencyKey("IDEMP-UPG-1")
                .build();

        SubscriptionCreditRedemptionResultDto result = redemptionService.redeemSubscriptionPlan(req, candidateUserAuth);

        assertThat(result.getRedemptionStatus()).isEqualTo(SubscriptionRedemptionStatus.COMPLETED);
        assertThat(result.getExistingSubscriptionId()).isEqualTo(401L);
        assertThat(result.getActivatedSubscriptionId()).isEqualTo(401L);
        verify(entitlementProvisioningService).onSubscriptionUpgradedOrDowngraded(eq(existingStarterSub), eq(2L), eq(22L), any());
    }

    @Test
    @DisplayName("Should execute RENEWAL credit redemption and extend active subscription period")
    void shouldExecuteRenewalSubscriptionRedemption() {
        when(redemptionRepository.findWithLockByIdempotencyKey("IDEMP-REN-1")).thenReturn(Optional.empty());
        when(subscriptionPlanRepository.findByCodeIgnoreCase("IND_PRO_MONTHLY")).thenReturn(Optional.of(proIndividualPlan));
        when(subscriptionPlanRepository.findById(2L)).thenReturn(Optional.of(proIndividualPlan));

        LocalDateTime existingPeriodEnd = LocalDateTime.now().plusDays(5);
        SubscriptionEntity existingProSub = SubscriptionEntity.builder()
                .id(402L)
                .billingAccountId(300L)
                .userId(50L)
                .planId(2L)
                .planVersionId(22L)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPeriodStart(LocalDateTime.now().minusDays(25))
                .currentPeriodEnd(existingPeriodEnd)
                .currentPrice(new BigDecimal("999.00"))
                .currency("INR")
                .build();
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(existingProSub));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-REN-902")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("SUB_PRO_POLICY")
                .policyVersion(1)
                .unitCreditPrice(new BigDecimal("400.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("400.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateUserAuth)))
                .thenReturn(CreditReservationDto.builder()
                        .id(802L)
                        .reservationReference("HCR-802")
                        .accountPositionId(500L)
                        .reservedCreditAmount(new BigDecimal("400.00"))
                        .reservationState(CreditReservationState.RESERVED)
                        .build());

        when(redemptionRepository.save(any(HirrCreditSubscriptionRedemptionEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditSubscriptionRedemptionEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(702L);
                    return e;
                });

        BillingAccountEntity billingAccount = BillingAccountEntity.builder()
                .id(300L)
                .accountNumber("BA-IND-50")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(50L)
                .status(BillingAccountStatus.ACTIVE)
                .build();
        when(billingAccountRepository.findByUserIdAndAccountType(50L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(billingAccount));

        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(subscriptionRepository.findById(402L)).thenReturn(Optional.of(existingProSub));

        SubscriptionEntitlementEntity renewedEnt = SubscriptionEntitlementEntity.builder()
                .id(3L)
                .subscriptionId(402L)
                .featureCode("PRO_FEATURE")
                .featureName("Pro Feature")
                .status(EntitlementStatus.ACTIVE)
                .build();
        when(entitlementProvisioningService.provisionForSubscription(any(), any())).thenReturn(List.of(renewedEnt));
        when(subscriptionEntitlementRepository.findBySubscriptionIdAndStatus(402L, EntitlementStatus.ACTIVE))
                .thenReturn(List.of(renewedEnt));

        when(reservationService.consumeReservation(any(), eq(candidateUserAuth)))
                .thenReturn(CreditConsumptionResultDto.builder()
                        .reservationReference("HCR-802")
                        .consumptionLedgerTxReference("HCTX-952")
                        .consumedCreditAmount(new BigDecimal("400.00"))
                        .walletAvailableCreditsAfter(new BigDecimal("600.00"))
                        .build());

        SubmitSubscriptionCreditRedemptionRequest req = SubmitSubscriptionCreditRedemptionRequest.builder()
                .planCode("IND_PRO_MONTHLY")
                .operationType(SubscriptionRedemptionOperationType.RENEWAL)
                .idempotencyKey("IDEMP-REN-1")
                .build();

        SubscriptionCreditRedemptionResultDto result = redemptionService.redeemSubscriptionPlan(req, candidateUserAuth);

        assertThat(result.getRedemptionStatus()).isEqualTo(SubscriptionRedemptionStatus.COMPLETED);
        assertThat(result.getPeriodEnd()).isEqualTo(existingPeriodEnd.plusMonths(1));
        verify(entitlementProvisioningService).onSubscriptionRenewed(eq(existingProSub), eq(existingPeriodEnd.plusMonths(1)), any());
    }

    // =========================================================================
    // 3. Eligibility, Downgrade & Insufficient Balance Rejection Tests
    // =========================================================================

    @Test
    @DisplayName("Should reject downgrade via UPGRADE credit redemption operation")
    void shouldRejectDowngradeViaCreditRedemption() {
        when(redemptionRepository.findWithLockByIdempotencyKey("IDEMP-DOWNGRADE")).thenReturn(Optional.empty());
        when(subscriptionPlanRepository.findByCodeIgnoreCase("IND_STARTER_MONTHLY")).thenReturn(Optional.of(starterIndividualPlan));
        when(subscriptionPlanRepository.findById(2L)).thenReturn(Optional.of(proIndividualPlan));

        SubscriptionEntity activeProSub = SubscriptionEntity.builder()
                .id(405L)
                .userId(50L)
                .planId(2L)
                .planVersionId(22L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPrice(new BigDecimal("999.00"))
                .build();
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(activeProSub));

        SubmitSubscriptionCreditRedemptionRequest req = SubmitSubscriptionCreditRedemptionRequest.builder()
                .planCode("IND_STARTER_MONTHLY")
                .operationType(SubscriptionRedemptionOperationType.UPGRADE)
                .idempotencyKey("IDEMP-DOWNGRADE")
                .build();

        assertThatThrownBy(() -> redemptionService.redeemSubscriptionPlan(req, candidateUserAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("ERR_CREDIT_REDEMPTION_DOWNGRADE_FORBIDDEN");

        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    @Test
    @DisplayName("Should reject redemption when pricing policy rejects insufficient available credits")
    void shouldRejectRedemptionWhenAvailableBalanceInsufficient() {
        candidateWallet.setAvailableCredits(new BigDecimal("100.00"));
        candidateWallet.setPendingCredits(new BigDecimal("900.00")); // Pending credits cannot be spent!

        when(redemptionRepository.findWithLockByIdempotencyKey("IDEMP-INSUFF-1")).thenReturn(Optional.empty());
        when(subscriptionPlanRepository.findByCodeIgnoreCase("IND_PRO_MONTHLY")).thenReturn(Optional.of(proIndividualPlan));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L)).thenReturn(List.of());
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-905")
                .eligible(false)
                .eligibilityDecisionCode("INSUFFICIENT_AVAILABLE_CREDITS")
                .totalCreditRequirement(new BigDecimal("400.00"))
                .rejectionReasons(List.of("Insufficient available credits: required 400.00, available 100.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        SubmitSubscriptionCreditRedemptionRequest req = SubmitSubscriptionCreditRedemptionRequest.builder()
                .planCode("IND_PRO_MONTHLY")
                .operationType(SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION)
                .idempotencyKey("IDEMP-INSUFF-1")
                .build();

        assertThatThrownBy(() -> redemptionService.redeemSubscriptionPlan(req, candidateUserAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("INSUFFICIENT_AVAILABLE_CREDITS");

        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    // =========================================================================
    // 4. Failure Recovery & Automatic Reservation Release Tests
    // =========================================================================

    @Test
    @DisplayName("Should automatically release credit reservation and mark FAILED when entitlement activation throws")
    void shouldReleaseReservationWhenEntitlementActivationFails() {
        when(redemptionRepository.findWithLockByIdempotencyKey("IDEMP-FAIL-ACT-1")).thenReturn(Optional.empty());
        when(subscriptionPlanRepository.findByCodeIgnoreCase("IND_PRO_MONTHLY")).thenReturn(Optional.of(proIndividualPlan));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L)).thenReturn(List.of());
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-910")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("SUB_PRO_POLICY")
                .policyVersion(1)
                .unitCreditPrice(new BigDecimal("400.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("400.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        CreditReservationDto activeReservation = CreditReservationDto.builder()
                .id(810L)
                .reservationReference("HCR-810")
                .accountPositionId(500L)
                .reservedCreditAmount(new BigDecimal("400.00"))
                .reservationState(CreditReservationState.RESERVED)
                .build();
        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateUserAuth)))
                .thenReturn(activeReservation);
        when(reservationService.getReservationByReference("HCR-810", candidateUserAuth))
                .thenReturn(activeReservation);

        when(redemptionRepository.save(any(HirrCreditSubscriptionRedemptionEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditSubscriptionRedemptionEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(710L);
                    return e;
                });

        BillingAccountEntity billingAccount = BillingAccountEntity.builder()
                .id(300L)
                .accountNumber("BA-IND-50")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(50L)
                .status(BillingAccountStatus.ACTIVE)
                .build();
        when(billingAccountRepository.findByUserIdAndAccountType(50L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(billingAccount));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> {
            SubscriptionEntity s = inv.getArgument(0);
            s.setId(410L);
            return s;
        });

        // Simulate failure during entitlement provisioning
        when(entitlementProvisioningService.provisionForSubscription(any(), any()))
                .thenThrow(new RuntimeException("Simulated entitlement provisioning database error"));

        SubmitSubscriptionCreditRedemptionRequest req = SubmitSubscriptionCreditRedemptionRequest.builder()
                .planCode("IND_PRO_MONTHLY")
                .operationType(SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION)
                .idempotencyKey("IDEMP-FAIL-ACT-1")
                .build();

        SubscriptionCreditRedemptionResultDto failedResult = redemptionService.redeemSubscriptionPlan(req, candidateUserAuth);

        assertThat(failedResult.getRedemptionStatus()).isEqualTo(SubscriptionRedemptionStatus.FAILED);
        assertThat(failedResult.getFailureCode()).isEqualTo("SUBSCRIPTION_ACTIVATION_FAILED");
        // Verify reservation was released and never consumed
        verify(reservationService).releaseReservation(any(ReleaseCreditReservationRequest.class), eq(candidateUserAuth));
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    @Test
    @DisplayName("Should compensate and reverse consumed credits when redemption is in COMPENSATION_PENDING state")
    void shouldCompensateRedemptionInCompensationPendingState() {
        HirrCreditSubscriptionRedemptionEntity pendingComp = HirrCreditSubscriptionRedemptionEntity.builder()
                .id(720L)
                .redemptionReference("CSRED-COMP-720")
                .accountPositionId(500L)
                .walletReference("HCW-USER-50")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(50L)
                .planId(2L)
                .planCode("IND_PRO_MONTHLY")
                .planName("Individual Pro")
                .planVersionId(22L)
                .planAudience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .operationType(SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION)
                .redemptionStatus(SubscriptionRedemptionStatus.COMPENSATION_PENDING)
                .pricingDecisionReference("HCPD-720")
                .pricingPolicyCode("SUB_PRO_POLICY")
                .pricingPolicyVersion(1)
                .creditsRequired(new BigDecimal("400.00"))
                .consumptionTxReference("HCTX-990")
                .idempotencyKey("IDEMP-COMP-720")
                .requestFingerprint("FP-720")
                .build();

        when(redemptionRepository.findWithLockByRedemptionReference("CSRED-COMP-720"))
                .thenReturn(Optional.of(pendingComp));
        when(redemptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        when(reservationService.reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(candidateUserAuth)))
                .thenReturn(CreditTransactionReversalDto.builder()
                        .originalTransactionReference("HCTX-990")
                        .compensatingTransactionReference("HCTX-REV-991")
                        .reversalAmount(new BigDecimal("400.00"))
                        .walletAvailableCreditsAfter(new BigDecimal("1000.00"))
                        .build());

        SubscriptionCreditRedemptionResultDto recovered = redemptionService.retryOrRecoverRedemption("CSRED-COMP-720", candidateUserAuth);

        assertThat(recovered.getRedemptionStatus()).isEqualTo(SubscriptionRedemptionStatus.COMPENSATED);
        assertThat(recovered.getCompensationTxReference()).isEqualTo("HCTX-REV-991");
        verify(reservationService).reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(candidateUserAuth));
    }

    // =========================================================================
    // 5. Idempotency & Security / Anti-Tampering Tests
    // =========================================================================

    @Test
    @DisplayName("Should return existing result on idempotent replay without duplicate credit deduction")
    void shouldReturnExistingResultOnIdempotentReplay() {
        HirrCreditSubscriptionRedemptionEntity completed = HirrCreditSubscriptionRedemptionEntity.builder()
                .id(730L)
                .redemptionReference("CSRED-DONE-730")
                .accountPositionId(500L)
                .walletReference("HCW-USER-50")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(50L)
                .planId(2L)
                .planCode("IND_PRO_MONTHLY")
                .planName("Individual Pro")
                .planVersionId(22L)
                .planAudience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .operationType(SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION)
                .redemptionStatus(SubscriptionRedemptionStatus.COMPLETED)
                .pricingDecisionReference("HCPD-730")
                .pricingPolicyCode("SUB_PRO_POLICY")
                .pricingPolicyVersion(1)
                .creditsRequired(new BigDecimal("400.00"))
                .activatedSubscriptionId(430L)
                .entitlementsProvisionedCount(1)
                .consumptionTxReference("HCTX-960")
                .idempotencyKey("IDEMP-REPLAY-1")
                .requestFingerprint("INDIVIDUAL_CREDIT_ACCOUNT:50:NULL:IND_PRO_MONTHLY:NEW_SUBSCRIPTION")
                .build();

        when(subscriptionPlanRepository.findByCodeIgnoreCase("IND_PRO_MONTHLY")).thenReturn(Optional.of(proIndividualPlan));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L)).thenReturn(List.of());
        when(redemptionRepository.findWithLockByIdempotencyKey("IDEMP-REPLAY-1"))
                .thenReturn(Optional.of(completed));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(subscriptionRepository.findById(430L)).thenReturn(Optional.of(SubscriptionEntity.builder()
                .id(430L)
                .status(SubscriptionStatus.ACTIVE)
                .build()));
        when(subscriptionEntitlementRepository.findBySubscriptionIdAndStatus(430L, EntitlementStatus.ACTIVE))
                .thenReturn(List.of());

        SubmitSubscriptionCreditRedemptionRequest req = SubmitSubscriptionCreditRedemptionRequest.builder()
                .planCode("IND_PRO_MONTHLY")
                .operationType(SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION)
                .idempotencyKey("IDEMP-REPLAY-1")
                .build();

        SubscriptionCreditRedemptionResultDto replayResult = redemptionService.redeemSubscriptionPlan(req, candidateUserAuth);

        assertThat(replayResult.getRedemptionReference()).isEqualTo("CSRED-DONE-730");
        assertThat(replayResult.getRedemptionStatus()).isEqualTo(SubscriptionRedemptionStatus.COMPLETED);
        assertThat(replayResult.isIdempotentReplay()).isTrue();
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    @Test
    @DisplayName("Should reject client-asserted price tampering when clientAssertedCredits mismatches authoritative policy price")
    void shouldRejectClientPriceTampering() {
        when(redemptionRepository.findWithLockByIdempotencyKey("IDEMP-TAMPER-1")).thenReturn(Optional.empty());
        when(subscriptionPlanRepository.findByCodeIgnoreCase("IND_PRO_MONTHLY")).thenReturn(Optional.of(proIndividualPlan));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L)).thenReturn(List.of());
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-940")
                .eligible(true)
                .totalCreditRequirement(new BigDecimal("400.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        SubmitSubscriptionCreditRedemptionRequest tamperedReq = SubmitSubscriptionCreditRedemptionRequest.builder()
                .planCode("IND_PRO_MONTHLY")
                .operationType(SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION)
                .clientAssertedCredits(new BigDecimal("10.00")) // Tampered lower credit cost!
                .idempotencyKey("IDEMP-TAMPER-1")
                .build();

        assertThatThrownBy(() -> redemptionService.redeemSubscriptionPlan(tamperedReq, candidateUserAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Client-supplied credit price (10.00) does not match authoritative Module 65 price (400.00)");

        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    @Test
    @DisplayName("Should enforce tenant isolation when company admin attempts to redeem using another company's wallet")
    void shouldEnforceCompanyTenantIsolation() {
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 20L))
                .thenReturn(Optional.empty());

        SubmitSubscriptionCreditRedemptionRequest crossTenantReq = SubmitSubscriptionCreditRedemptionRequest.builder()
                .companyId(100L)
                .planCode("COMP_ENTERPRISE_ANNUAL")
                .operationType(SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION)
                .idempotencyKey("IDEMP-CROSS-TENANT")
                .build();

        assertThatThrownBy(() -> redemptionService.redeemSubscriptionPlan(crossTenantReq, company200AdminAuth))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Only active COMPANY_OWNER or COMPANY_ADMIN of company 100 can redeem company subscription plans");

        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }
}

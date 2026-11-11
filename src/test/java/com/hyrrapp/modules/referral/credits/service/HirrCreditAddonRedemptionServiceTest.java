package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entitlement.EntitlementSource;
import com.hyrrapp.modules.billing.entitlement.EntitlementStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementEntity;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAddonRedemptionEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAddonRedemptionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditAddonRedemptionServiceImpl;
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
class HirrCreditAddonRedemptionServiceTest {

    @Mock
    private HirrCreditAddonRedemptionRepository addonRedemptionRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private HirrCreditPricingPolicyService pricingPolicyService;

    @Mock
    private HirrCreditReservationService reservationService;

    @Mock
    private AddonProductRepository addonProductRepository;

    @Mock
    private AddonPurchaseRepository addonPurchaseRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private SubscriptionEntitlementRepository subscriptionEntitlementRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private HirrCreditAddonRedemptionServiceImpl addonRedemptionService;

    private Authentication candidateUserAuth;
    private Authentication company100AdminAuth;
    private Authentication company200AdminAuth;

    private HirrCreditAccountPositionEntity candidateWallet;
    private HirrCreditAccountPositionEntity company100Wallet;

    private AddonProductEntity resumeExportPackAddon;
    private AddonProductEntity nonStackableBadgeAddon;
    private AddonProductEntity companyJobSlotPackAddon;
    private SubscriptionPlanEntity proIndividualPlan;
    private SubscriptionEntity activeIndividualSub;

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

        activeIndividualSub = SubscriptionEntity.builder()
                .id(400L)
                .billingAccountId(300L)
                .userId(50L)
                .planId(2L)
                .planVersionId(22L)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPeriodStart(LocalDateTime.now().minusDays(5))
                .currentPeriodEnd(LocalDateTime.now().plusDays(25))
                .build();

        resumeExportPackAddon = AddonProductEntity.builder()
                .id(10L)
                .code("ADDON_RESUME_EXPORTS_5")
                .name("5 Extra Resume Exports Pack")
                .description("Grants 5 additional resume export units.")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .category("RESUME")
                .price(new BigDecimal("199.00"))
                .currency("INR")
                .billingType(BillingInterval.ONE_TIME)
                .quantityUnits(5)
                .status(PlanStatus.ACTIVE)
                .featureCode("RESUME_EXPORTS")
                .entitlementValueType(EntitlementValueType.NUMERIC)
                .requiresActiveSubscription(false)
                .allowStacking(true)
                .maxQuantityPerRedemption(5)
                .defaultDurationDays(30)
                .build();

        nonStackableBadgeAddon = AddonProductEntity.builder()
                .id(11L)
                .code("ADDON_FEATURED_CANDIDATE_BADGE")
                .name("Featured Candidate Profile Badge")
                .description("Highlights candidate profile to recruiters.")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .category("PROFILE")
                .price(new BigDecimal("299.00"))
                .currency("INR")
                .billingType(BillingInterval.MONTHLY)
                .quantityUnits(1)
                .status(PlanStatus.ACTIVE)
                .featureCode("FEATURED_PROFILE_BADGE")
                .entitlementValueType(EntitlementValueType.BOOLEAN)
                .requiresActiveSubscription(true)
                .allowStacking(false)
                .maxQuantityPerRedemption(1)
                .defaultDurationDays(30)
                .build();

        companyJobSlotPackAddon = AddonProductEntity.builder()
                .id(12L)
                .code("COMP_ADDON_JOB_SLOTS_10")
                .name("10 Additional Job Posting Slots")
                .audience(PlanAudience.COMPANY)
                .category("RECRUITMENT")
                .price(new BigDecimal("4999.00"))
                .currency("INR")
                .billingType(BillingInterval.ONE_TIME)
                .quantityUnits(10)
                .status(PlanStatus.ACTIVE)
                .featureCode("JOB_POSTINGS")
                .entitlementValueType(EntitlementValueType.NUMERIC)
                .requiresActiveSubscription(true)
                .allowStacking(true)
                .maxQuantityPerRedemption(10)
                .defaultDurationDays(60)
                .build();
    }

    // =========================================================================
    // 1. Eligible Add-On Listing & Read-Only Preview Tests
    // =========================================================================

    @Test
    @DisplayName("Should list eligible add-ons with authoritative Module 65 credit pricing")
    void shouldListRedeemableAddons() {
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(activeIndividualSub));
        when(subscriptionPlanRepository.findById(2L))
                .thenReturn(Optional.of(proIndividualPlan));
        when(addonProductRepository.findByAudienceAndStatus(PlanAudience.INDIVIDUAL_USER, PlanStatus.ACTIVE))
                .thenReturn(List.of(resumeExportPackAddon));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-ADDON-1")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("ADDON_EXPORT_POLICY")
                .policyVersion(1)
                .unitCreditPrice(new BigDecimal("120.00"))
                .discountCreditAmount(new BigDecimal("20.00"))
                .totalCreditRequirement(new BigDecimal("100.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        List<CreditRedeemableAddonDto> addons = addonRedemptionService.listRedeemableAddons(null, candidateUserAuth);

        assertThat(addons).hasSize(1);
        CreditRedeemableAddonDto dto = addons.get(0);
        assertThat(dto.getAddonCode()).isEqualTo("ADDON_RESUME_EXPORTS_5");
        assertThat(dto.isCreditRedemptionEnabled()).isTrue();
        assertThat(dto.isEligibleForAccount()).isTrue();
        assertThat(dto.getUnitCreditsRequired()).isEqualByComparingTo("100.00");
        assertThat(dto.isSufficientCreditsForSinglePack()).isTrue();
    }

    @Test
    @DisplayName("Should preview multi-quantity add-on credit redemption without reserving or deducting credits")
    void shouldPreviewAddonRedemptionWithoutReservingCredits() {
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(addonProductRepository.findByCodeIgnoreCase("ADDON_RESUME_EXPORTS_5"))
                .thenReturn(Optional.of(resumeExportPackAddon));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(activeIndividualSub));
        when(subscriptionPlanRepository.findById(2L))
                .thenReturn(Optional.of(proIndividualPlan));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-ADDON-PREV-2")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("ADDON_EXPORT_POLICY")
                .policyVersion(1)
                .unitCreditPrice(new BigDecimal("100.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("200.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        PreviewAddonCreditRedemptionRequest req = PreviewAddonCreditRedemptionRequest.builder()
                .addonCode("ADDON_RESUME_EXPORTS_5")
                .quantity(2)
                .build();

        AddonCreditRedemptionPreviewDto preview = addonRedemptionService.previewAddonRedemption(req, candidateUserAuth);

        assertThat(preview.isEligible()).isTrue();
        assertThat(preview.getRequestedQuantity()).isEqualTo(2);
        assertThat(preview.getGrantedUnits()).isEqualTo(10); // 2 packs * 5 units
        assertThat(preview.getTotalCreditsRequired()).isEqualByComparingTo("200.00");
        assertThat(preview.getProjectedAvailableCreditsAfter()).isEqualByComparingTo("800.00");
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    // =========================================================================
    // 2. End-to-End Redemption & Stacking Tests
    // =========================================================================

    @Test
    @DisplayName("Should execute add-on credit redemption, create AddonPurchase, activate ADDON entitlement, and consume credits")
    void shouldExecuteAddonRedemptionAndActivateEntitlements() {
        when(addonRedemptionRepository.findWithLockByIdempotencyKey("IDEMP-ADDON-1")).thenReturn(Optional.empty());
        when(addonProductRepository.findByCodeIgnoreCase("ADDON_RESUME_EXPORTS_5"))
                .thenReturn(Optional.of(resumeExportPackAddon));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(activeIndividualSub));
        when(subscriptionPlanRepository.findById(2L))
                .thenReturn(Optional.of(proIndividualPlan));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-ADDON-AUTH-1")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("ADDON_EXPORT_POLICY")
                .policyVersion(1)
                .unitCreditPrice(new BigDecimal("100.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("200.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth))).thenReturn(decision);

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateUserAuth)))
                .thenReturn(CreditReservationDto.builder()
                        .id(850L)
                        .reservationReference("HCR-ADDON-850")
                        .accountPositionId(500L)
                        .reservedCreditAmount(new BigDecimal("200.00"))
                        .reservationState(CreditReservationState.RESERVED)
                        .build());

        when(addonRedemptionRepository.save(any(HirrCreditAddonRedemptionEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditAddonRedemptionEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(750L);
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

        when(addonPurchaseRepository.findByRedemptionReference(any())).thenReturn(Optional.empty());
        when(addonPurchaseRepository.save(any(AddonPurchaseEntity.class)))
                .thenAnswer(inv -> {
                    AddonPurchaseEntity p = inv.getArgument(0);
                    if (p.getId() == null) p.setId(610L);
                    return p;
                });

        when(subscriptionEntitlementRepository.findBySubscriptionIdAndFeatureCodeAndSource(
                400L, "RESUME_EXPORTS", EntitlementSource.ADDON)).thenReturn(Optional.empty());
        when(subscriptionEntitlementRepository.save(any(SubscriptionEntitlementEntity.class)))
                .thenAnswer(inv -> {
                    SubscriptionEntitlementEntity ent = inv.getArgument(0);
                    if (ent.getId() == null) ent.setId(910L);
                    return ent;
                });

        when(reservationService.consumeReservation(any(), eq(candidateUserAuth)))
                .thenReturn(CreditConsumptionResultDto.builder()
                        .reservationReference("HCR-ADDON-850")
                        .consumptionLedgerTxReference("HCTX-ADDON-950")
                        .consumedCreditAmount(new BigDecimal("200.00"))
                        .walletAvailableCreditsAfter(new BigDecimal("800.00"))
                        .build());

        SubmitAddonCreditRedemptionRequest req = SubmitAddonCreditRedemptionRequest.builder()
                .addonCode("ADDON_RESUME_EXPORTS_5")
                .quantity(2)
                .clientAssertedCredits(new BigDecimal("200.00"))
                .idempotencyKey("IDEMP-ADDON-1")
                .build();

        AddonCreditRedemptionResultDto result = addonRedemptionService.redeemAddon(req, candidateUserAuth);

        assertThat(result.getRedemptionStatus()).isEqualTo(AddonRedemptionStatus.COMPLETED);
        assertThat(result.getRequestedQuantity()).isEqualTo(2);
        assertThat(result.getGrantedUnits()).isEqualTo(10);
        assertThat(result.getAddonPurchaseId()).isEqualTo(610L);
        assertThat(result.getActivatedEntitlementId()).isEqualTo(910L);
        assertThat(result.getEntitlementSource()).isEqualTo(EntitlementSource.ADDON);
        assertThat(result.getConsumptionTxReference()).isEqualTo("HCTX-ADDON-950");
        assertThat(result.getCreditsRequired()).isEqualByComparingTo("200.00");
    }

    @Test
    @DisplayName("Should stack numeric entitlement units when stackable add-on is redeemed again")
    void shouldStackNumericEntitlementUnitsOnSubsequentRedemption() {
        when(addonRedemptionRepository.findWithLockByIdempotencyKey("IDEMP-STACK-2")).thenReturn(Optional.empty());
        when(addonProductRepository.findByCodeIgnoreCase("ADDON_RESUME_EXPORTS_5"))
                .thenReturn(Optional.of(resumeExportPackAddon));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(activeIndividualSub));
        when(subscriptionPlanRepository.findById(2L))
                .thenReturn(Optional.of(proIndividualPlan));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth)))
                .thenReturn(CreditPricingDecisionDto.builder()
                        .decisionReference("HCPD-STACK-2")
                        .eligible(true)
                        .policyCode("ADDON_EXPORT_POLICY")
                        .policyVersion(1)
                        .unitCreditPrice(new BigDecimal("100.00"))
                        .totalCreditRequirement(new BigDecimal("100.00"))
                        .build());

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateUserAuth)))
                .thenReturn(CreditReservationDto.builder()
                        .id(851L)
                        .reservationReference("HCR-STACK-851")
                        .accountPositionId(500L)
                        .reservedCreditAmount(new BigDecimal("100.00"))
                        .reservationState(CreditReservationState.RESERVED)
                        .build());

        when(addonRedemptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(billingAccountRepository.findByUserIdAndAccountType(50L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(BillingAccountEntity.builder()
                        .id(300L)
                        .accountNumber("BA-IND-50")
                        .accountType(BillingAccountType.INDIVIDUAL)
                        .userId(50L)
                        .status(BillingAccountStatus.ACTIVE)
                        .build()));

        when(addonPurchaseRepository.findByRedemptionReference(any())).thenReturn(Optional.empty());
        when(addonPurchaseRepository.save(any())).thenAnswer(inv -> {
            AddonPurchaseEntity p = inv.getArgument(0);
            if (p.getId() == null) p.setId(611L);
            return p;
        });

        SubscriptionEntitlementEntity existingEnt = SubscriptionEntitlementEntity.builder()
                .id(910L)
                .subscriptionId(400L)
                .billingAccountId(300L)
                .planId(2L)
                .featureCode("RESUME_EXPORTS")
                .valueType(EntitlementValueType.NUMERIC)
                .numericValue(10L)
                .source(EntitlementSource.ADDON)
                .effectiveFrom(LocalDateTime.now().minusDays(2))
                .effectiveTo(LocalDateTime.now().plusDays(28))
                .status(EntitlementStatus.ACTIVE)
                .provisionedOperationRef("CARED-PREVIOUS")
                .build();
        when(subscriptionEntitlementRepository.findBySubscriptionIdAndFeatureCodeAndSource(
                400L, "RESUME_EXPORTS", EntitlementSource.ADDON)).thenReturn(Optional.of(existingEnt));
        when(subscriptionEntitlementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        when(reservationService.consumeReservation(any(), eq(candidateUserAuth)))
                .thenReturn(CreditConsumptionResultDto.builder()
                        .reservationReference("HCR-STACK-851")
                        .consumptionLedgerTxReference("HCTX-STACK-951")
                        .consumedCreditAmount(new BigDecimal("100.00"))
                        .build());

        SubmitAddonCreditRedemptionRequest req = SubmitAddonCreditRedemptionRequest.builder()
                .addonCode("ADDON_RESUME_EXPORTS_5")
                .quantity(1)
                .idempotencyKey("IDEMP-STACK-2")
                .build();

        AddonCreditRedemptionResultDto result = addonRedemptionService.redeemAddon(req, candidateUserAuth);

        assertThat(result.getRedemptionStatus()).isEqualTo(AddonRedemptionStatus.COMPLETED);
        assertThat(existingEnt.getNumericValue()).isEqualTo(15L); // 10 existing + 5 newly granted
    }

    // =========================================================================
    // 3. Eligibility, Prerequisite Subscription & Non-Stackable Conflict Tests
    // =========================================================================

    @Test
    @DisplayName("Should reject add-on redemption when active subscription is required but missing")
    void shouldRejectAddonWhenActiveSubscriptionRequiredButMissing() {
        when(addonRedemptionRepository.findWithLockByIdempotencyKey("IDEMP-REQ-SUB")).thenReturn(Optional.empty());
        when(addonProductRepository.findByCodeIgnoreCase("ADDON_FEATURED_CANDIDATE_BADGE"))
                .thenReturn(Optional.of(nonStackableBadgeAddon));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of()); // No active subscription!

        SubmitAddonCreditRedemptionRequest req = SubmitAddonCreditRedemptionRequest.builder()
                .addonCode("ADDON_FEATURED_CANDIDATE_BADGE")
                .quantity(1)
                .idempotencyKey("IDEMP-REQ-SUB")
                .build();

        assertThatThrownBy(() -> addonRedemptionService.redeemAddon(req, candidateUserAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("ERR_ADDON_REQUIRES_ACTIVE_SUBSCRIPTION");

        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    @Test
    @DisplayName("Should reject duplicate redemption of non-stackable add-on when already active")
    void shouldRejectDuplicateNonStackableAddonWhenAlreadyActive() {
        when(addonRedemptionRepository.findWithLockByIdempotencyKey("IDEMP-NON-STACK")).thenReturn(Optional.empty());
        when(addonProductRepository.findByCodeIgnoreCase("ADDON_FEATURED_CANDIDATE_BADGE"))
                .thenReturn(Optional.of(nonStackableBadgeAddon));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(activeIndividualSub));
        when(subscriptionPlanRepository.findById(2L))
                .thenReturn(Optional.of(proIndividualPlan));

        SubscriptionEntitlementEntity activeBadgeEnt = SubscriptionEntitlementEntity.builder()
                .id(920L)
                .subscriptionId(400L)
                .billingAccountId(300L)
                .planId(2L)
                .featureCode("FEATURED_PROFILE_BADGE")
                .valueType(EntitlementValueType.BOOLEAN)
                .booleanValue(true)
                .source(EntitlementSource.ADDON)
                .effectiveFrom(LocalDateTime.now().minusDays(1))
                .effectiveTo(LocalDateTime.now().plusDays(29))
                .status(EntitlementStatus.ACTIVE)
                .build();
        when(subscriptionEntitlementRepository.findBySubscriptionIdAndFeatureCodeAndSource(
                400L, "FEATURED_PROFILE_BADGE", EntitlementSource.ADDON))
                .thenReturn(Optional.of(activeBadgeEnt));

        SubmitAddonCreditRedemptionRequest req = SubmitAddonCreditRedemptionRequest.builder()
                .addonCode("ADDON_FEATURED_CANDIDATE_BADGE")
                .quantity(1)
                .idempotencyKey("IDEMP-NON-STACK")
                .build();

        assertThatThrownBy(() -> addonRedemptionService.redeemAddon(req, candidateUserAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("ERR_ADDON_ALREADY_ACTIVE_NON_STACKABLE");

        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    @Test
    @DisplayName("Should reject unsupported quantity exceeding add-on maxQuantityPerRedemption")
    void shouldRejectInvalidQuantityExceedingMax() {
        when(addonRedemptionRepository.findWithLockByIdempotencyKey("IDEMP-QTY-EXCEED")).thenReturn(Optional.empty());
        when(addonProductRepository.findByCodeIgnoreCase("ADDON_RESUME_EXPORTS_5"))
                .thenReturn(Optional.of(resumeExportPackAddon));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(activeIndividualSub));
        when(subscriptionPlanRepository.findById(2L))
                .thenReturn(Optional.of(proIndividualPlan));

        SubmitAddonCreditRedemptionRequest req = SubmitAddonCreditRedemptionRequest.builder()
                .addonCode("ADDON_RESUME_EXPORTS_5")
                .quantity(25) // exceeds maxQuantityPerRedemption = 5
                .idempotencyKey("IDEMP-QTY-EXCEED")
                .build();

        assertThatThrownBy(() -> addonRedemptionService.redeemAddon(req, candidateUserAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("ERR_ADDON_QUANTITY_INVALID");

        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    // =========================================================================
    // 4. Failure Recovery, Automatic Release & Rollback Tests
    // =========================================================================

    @Test
    @DisplayName("Should automatically release credit reservation and mark FAILED when entitlement activation throws")
    void shouldReleaseReservationWhenAddonActivationFails() {
        when(addonRedemptionRepository.findWithLockByIdempotencyKey("IDEMP-ADDON-FAIL-1")).thenReturn(Optional.empty());
        when(addonProductRepository.findByCodeIgnoreCase("ADDON_RESUME_EXPORTS_5"))
                .thenReturn(Optional.of(resumeExportPackAddon));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(activeIndividualSub));
        when(subscriptionPlanRepository.findById(2L))
                .thenReturn(Optional.of(proIndividualPlan));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth)))
                .thenReturn(CreditPricingDecisionDto.builder()
                        .decisionReference("HCPD-FAIL-1")
                        .eligible(true)
                        .policyCode("ADDON_EXPORT_POLICY")
                        .policyVersion(1)
                        .unitCreditPrice(new BigDecimal("100.00"))
                        .totalCreditRequirement(new BigDecimal("100.00"))
                        .build());

        CreditReservationDto activeReservation = CreditReservationDto.builder()
                .id(860L)
                .reservationReference("HCR-FAIL-860")
                .accountPositionId(500L)
                .reservedCreditAmount(new BigDecimal("100.00"))
                .reservationState(CreditReservationState.RESERVED)
                .build();
        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateUserAuth)))
                .thenReturn(activeReservation);
        when(reservationService.getReservationByReference("HCR-FAIL-860", candidateUserAuth))
                .thenReturn(activeReservation);

        when(addonRedemptionRepository.save(any())).thenAnswer(inv -> {
            HirrCreditAddonRedemptionEntity e = inv.getArgument(0);
            if (e.getId() == null) e.setId(760L);
            return e;
        });

        when(billingAccountRepository.findByUserIdAndAccountType(50L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(BillingAccountEntity.builder()
                        .id(300L)
                        .accountNumber("BA-IND-50")
                        .accountType(BillingAccountType.INDIVIDUAL)
                        .userId(50L)
                        .status(BillingAccountStatus.ACTIVE)
                        .build()));

        when(addonPurchaseRepository.findByRedemptionReference(any())).thenReturn(Optional.empty());
        when(addonPurchaseRepository.save(any()))
                .thenThrow(new RuntimeException("Simulated database error saving AddonPurchaseEntity"));

        SubmitAddonCreditRedemptionRequest req = SubmitAddonCreditRedemptionRequest.builder()
                .addonCode("ADDON_RESUME_EXPORTS_5")
                .quantity(1)
                .idempotencyKey("IDEMP-ADDON-FAIL-1")
                .build();

        AddonCreditRedemptionResultDto failedResult = addonRedemptionService.redeemAddon(req, candidateUserAuth);

        assertThat(failedResult.getRedemptionStatus()).isEqualTo(AddonRedemptionStatus.FAILED);
        assertThat(failedResult.getFailureCode()).isEqualTo("ADDON_ACTIVATION_FAILED");
        verify(reservationService).releaseReservation(any(ReleaseCreditReservationRequest.class), eq(candidateUserAuth));
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    @Test
    @DisplayName("Should compensate and reverse consumed credits when add-on redemption is in COMPENSATION_PENDING state")
    void shouldCompensateRedemptionInCompensationPendingState() {
        HirrCreditAddonRedemptionEntity pendingComp = HirrCreditAddonRedemptionEntity.builder()
                .id(770L)
                .redemptionReference("CARED-COMP-770")
                .accountPositionId(500L)
                .walletReference("HCW-USER-50")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(50L)
                .addonId(10L)
                .addonCode("ADDON_RESUME_EXPORTS_5")
                .addonName("5 Extra Resume Exports Pack")
                .addonAudience(PlanAudience.INDIVIDUAL_USER)
                .featureCode("RESUME_EXPORTS")
                .requestedQuantity(1)
                .grantedUnits(5)
                .redemptionStatus(AddonRedemptionStatus.COMPENSATION_PENDING)
                .pricingDecisionReference("HCPD-770")
                .pricingPolicyCode("ADDON_EXPORT_POLICY")
                .pricingPolicyVersion(1)
                .creditsRequired(new BigDecimal("100.00"))
                .consumptionTxReference("HCTX-ADDON-990")
                .idempotencyKey("IDEMP-ADDON-COMP-770")
                .requestFingerprint("FP-770")
                .build();

        when(addonRedemptionRepository.findWithLockByRedemptionReference("CARED-COMP-770"))
                .thenReturn(Optional.of(pendingComp));
        when(addonRedemptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        when(reservationService.reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(candidateUserAuth)))
                .thenReturn(CreditTransactionReversalDto.builder()
                        .originalTransactionReference("HCTX-ADDON-990")
                        .compensatingTransactionReference("HCTX-ADDON-REV-991")
                        .reversalAmount(new BigDecimal("100.00"))
                        .walletAvailableCreditsAfter(new BigDecimal("1000.00"))
                        .build());

        AddonCreditRedemptionResultDto recovered = addonRedemptionService.retryOrRecoverRedemption("CARED-COMP-770", candidateUserAuth);

        assertThat(recovered.getRedemptionStatus()).isEqualTo(AddonRedemptionStatus.COMPENSATED);
        assertThat(recovered.getCompensationTxReference()).isEqualTo("HCTX-ADDON-REV-991");
        verify(reservationService).reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(candidateUserAuth));
    }

    // =========================================================================
    // 5. Idempotency & Security / Anti-Tampering Tests
    // =========================================================================

    @Test
    @DisplayName("Should return existing result on idempotent replay without duplicate credit deduction or duplicate entitlement")
    void shouldReturnExistingResultOnIdempotentReplay() {
        HirrCreditAddonRedemptionEntity completed = HirrCreditAddonRedemptionEntity.builder()
                .id(780L)
                .redemptionReference("CARED-DONE-780")
                .accountPositionId(500L)
                .walletReference("HCW-USER-50")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(50L)
                .addonId(10L)
                .addonCode("ADDON_RESUME_EXPORTS_5")
                .addonName("5 Extra Resume Exports Pack")
                .addonAudience(PlanAudience.INDIVIDUAL_USER)
                .featureCode("RESUME_EXPORTS")
                .requestedQuantity(2)
                .grantedUnits(10)
                .redemptionStatus(AddonRedemptionStatus.COMPLETED)
                .pricingDecisionReference("HCPD-780")
                .pricingPolicyCode("ADDON_EXPORT_POLICY")
                .pricingPolicyVersion(1)
                .creditsRequired(new BigDecimal("200.00"))
                .addonPurchaseId(610L)
                .activatedEntitlementId(910L)
                .entitlementSource(EntitlementSource.ADDON)
                .consumptionTxReference("HCTX-ADDON-960")
                .idempotencyKey("IDEMP-ADDON-REPLAY-1")
                .requestFingerprint("INDIVIDUAL_CREDIT_ACCOUNT:50:NULL:ADDON_RESUME_EXPORTS_5:2")
                .build();

        when(addonProductRepository.findByCodeIgnoreCase("ADDON_RESUME_EXPORTS_5"))
                .thenReturn(Optional.of(resumeExportPackAddon));
        when(addonRedemptionRepository.findWithLockByIdempotencyKey("IDEMP-ADDON-REPLAY-1"))
                .thenReturn(Optional.of(completed));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        SubmitAddonCreditRedemptionRequest req = SubmitAddonCreditRedemptionRequest.builder()
                .addonCode("ADDON_RESUME_EXPORTS_5")
                .quantity(2)
                .idempotencyKey("IDEMP-ADDON-REPLAY-1")
                .build();

        AddonCreditRedemptionResultDto replayResult = addonRedemptionService.redeemAddon(req, candidateUserAuth);

        assertThat(replayResult.getRedemptionReference()).isEqualTo("CARED-DONE-780");
        assertThat(replayResult.getRedemptionStatus()).isEqualTo(AddonRedemptionStatus.COMPLETED);
        assertThat(replayResult.isIdempotentReplay()).isTrue();
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
        verify(reservationService, never()).consumeReservation(any(), any());
        verify(addonPurchaseRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject client-asserted price tampering when clientAssertedCredits mismatches authoritative policy price")
    void shouldRejectClientPriceTampering() {
        when(addonRedemptionRepository.findWithLockByIdempotencyKey("IDEMP-ADDON-TAMPER-1")).thenReturn(Optional.empty());
        when(addonProductRepository.findByCodeIgnoreCase("ADDON_RESUME_EXPORTS_5"))
                .thenReturn(Optional.of(resumeExportPackAddon));
        when(subscriptionRepository.findActiveSubscriptionsByUserId(50L))
                .thenReturn(List.of(activeIndividualSub));
        when(subscriptionPlanRepository.findById(2L))
                .thenReturn(Optional.of(proIndividualPlan));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 50L))
                .thenReturn(Optional.of(candidateWallet));

        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateUserAuth)))
                .thenReturn(CreditPricingDecisionDto.builder()
                        .decisionReference("HCPD-TAMPER-1")
                        .eligible(true)
                        .totalCreditRequirement(new BigDecimal("200.00"))
                        .build());

        SubmitAddonCreditRedemptionRequest tamperedReq = SubmitAddonCreditRedemptionRequest.builder()
                .addonCode("ADDON_RESUME_EXPORTS_5")
                .quantity(2)
                .clientAssertedCredits(new BigDecimal("15.00")) // Tampered lower credit cost!
                .idempotencyKey("IDEMP-ADDON-TAMPER-1")
                .build();

        assertThatThrownBy(() -> addonRedemptionService.redeemAddon(tamperedReq, candidateUserAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Client-supplied credit price (15.00) does not match authoritative Module 65 price (200.00)");

        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    @Test
    @DisplayName("Should enforce tenant isolation when company admin attempts to redeem add-ons using another company's wallet")
    void shouldEnforceCompanyTenantIsolation() {
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 20L))
                .thenReturn(Optional.empty());

        SubmitAddonCreditRedemptionRequest crossTenantReq = SubmitAddonCreditRedemptionRequest.builder()
                .companyId(100L)
                .addonCode("COMP_ADDON_JOB_SLOTS_10")
                .quantity(1)
                .idempotencyKey("IDEMP-ADDON-CROSS-TENANT")
                .build();

        assertThatThrownBy(() -> addonRedemptionService.redeemAddon(crossTenantReq, company200AdminAuth))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Only active COMPANY_OWNER or COMPANY_ADMIN of company 100 can redeem company add-ons");

        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }
}


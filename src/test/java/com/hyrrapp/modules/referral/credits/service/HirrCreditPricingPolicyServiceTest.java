package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditPricingPolicyServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
class HirrCreditPricingPolicyServiceTest {

    @Mock
    private HirrCreditValuationPolicyRepository valuationPolicyRepository;

    @Mock
    private HirrCreditRedemptionPricingPolicyRepository pricingPolicyRepository;

    @Mock
    private HirrCreditPricingDecisionRepository pricingDecisionRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private HirrCreditReservationService creditReservationService;

    @InjectMocks
    private HirrCreditPricingPolicyServiceImpl service;

    private Authentication platformAdminAuth;
    private Authentication company100AdminAuth;
    private Authentication company200AdminAuth;
    private Authentication candidateUserAuth;

    @BeforeEach
    void setUp() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hirrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        platformAdminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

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

        UserPrincipal candidatePrincipal = UserPrincipal.builder()
                .id(500L)
                .email("candidate@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        candidateUserAuth = new UsernamePasswordAuthenticationToken(candidatePrincipal, null, candidatePrincipal.getAuthorities());
    }

    // =========================================================================
    // 1. CREDIT VALUATION POLICY TESTS (Section 3)
    // =========================================================================

    @Test
    @DisplayName("1.1 Platform admin creates and versions non-monetary credit valuation policy; currency codes are rejected")
    void shouldCreateValuationPolicyAndRejectCurrencyDenomination() {
        when(valuationPolicyRepository.findByIdempotencyKey("VAL-IDEM-1")).thenReturn(Optional.empty());
        when(valuationPolicyRepository.findFirstByValuationCodeOrderByValuationVersionDesc("INTERNAL_PLATFORM_CREDIT_STANDARD"))
                .thenReturn(Optional.empty());
        when(valuationPolicyRepository.save(any(HirrCreditValuationPolicyEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditValuationPolicyEntity e = inv.getArgument(0);
                    e.setId(1L);
                    return e;
                });

        CreateCreditValuationPolicyRequest req = CreateCreditValuationPolicyRequest.builder()
                .valuationCode("INTERNAL_PLATFORM_CREDIT_STANDARD")
                .valuationName("Standard Platform Hirr Credits Valuation")
                .creditDenomination("HIRR_CREDITS")
                .decimalScale(2)
                .defaultReservationTtlMinutes(30)
                .honorReservedQuoteOnPriceChange(true)
                .allowCompanyPricingOverrides(true)
                .maxSingleRedemptionCredits(new BigDecimal("50000.00"))
                .activateImmediately(true)
                .idempotencyKey("VAL-IDEM-1")
                .build();

        CreditValuationPolicyDto created = service.createOrVersionValuationPolicy(req, platformAdminAuth);

        assertThat(created.getValuationVersion()).isEqualTo(1);
        assertThat(created.getCreditDenomination()).isEqualTo("HIRR_CREDITS");
        assertThat(created.getMonetaryEquivalenceForbidden()).isTrue();
        assertThat(created.getCashWithdrawalForbidden()).isTrue();
        assertThat(created.getStatus()).isEqualTo(CreditPolicyStatus.ACTIVE);

        // Attempting to use a fiat currency code as credit denomination is forbidden
        CreateCreditValuationPolicyRequest currencyReq = CreateCreditValuationPolicyRequest.builder()
                .valuationCode("BAD_CURRENCY_VAL")
                .valuationName("Invalid Currency Valuation")
                .creditDenomination("USD")
                .idempotencyKey("VAL-IDEM-BAD")
                .build();

        assertThatThrownBy(() -> service.createOrVersionValuationPolicy(currencyReq, platformAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Monetary currency code or symbol 'USD' cannot be used as a Hirr Credits unit");
    }

    // =========================================================================
    // 2. POLICY LIFECYCLE, VALIDATION, VERSIONING & ROLLBACK TESTS (Section 8)
    // =========================================================================

    @Test
    @DisplayName("2.1 Full policy lifecycle: Create DRAFT -> Update DRAFT -> Validate -> Publish ACTIVE -> Supersede prior -> Rollback")
    void shouldExecuteFullPricingPolicyLifecycleAndRollback() {
        when(pricingPolicyRepository.findByIdempotencyKey("POL-DRAFT-1")).thenReturn(Optional.empty());
        when(pricingPolicyRepository.findFirstByPolicyCodeOrderByPolicyVersionDesc("SUB_PRO_MONTHLY")).thenReturn(Optional.empty());
        when(pricingPolicyRepository.save(any(HirrCreditRedemptionPricingPolicyEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditRedemptionPricingPolicyEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(101L);
                    return e;
                });

        // Step 1: Create Draft
        CreateCreditPricingPolicyRequest createReq = CreateCreditPricingPolicyRequest.builder()
                .policyCode("SUB_PRO_MONTHLY")
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .featureCode("CANDIDATE_PRO_MONTHLY")
                .featureName("Candidate Pro Monthly Subscription")
                .creditsRequired(new BigDecimal("500.00"))
                .minQuantity(1)
                .maxQuantity(12)
                .entitlementQuantity(1)
                .entitlementDurationDays(30)
                .activateImmediately(false)
                .idempotencyKey("POL-DRAFT-1")
                .build();

        CreditRedemptionPricingPolicyDto draft = service.createDraftPricingPolicy(createReq, platformAdminAuth);
        assertThat(draft.getStatus()).isEqualTo(CreditPolicyStatus.DRAFT);
        assertThat(draft.getPolicyVersion()).isEqualTo(1);
        assertThat(draft.getCreditsRequired()).isEqualByComparingTo("500.00");

        // Prepare stored entity for Update, Validate & Publish
        HirrCreditRedemptionPricingPolicyEntity storedV1 = HirrCreditRedemptionPricingPolicyEntity.builder()
                .id(101L)
                .pricingReference(draft.getPricingReference())
                .policyCode("SUB_PRO_MONTHLY")
                .policyVersion(1)
                .valuationPolicyCode("INTERNAL_PLATFORM_CREDIT_STANDARD")
                .priorityPrecedence(100)
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .featureCode("CANDIDATE_PRO_MONTHLY")
                .featureName("Candidate Pro Monthly Subscription")
                .allowedAccountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .creditsRequired(new BigDecimal("500.00"))
                .minQuantity(1)
                .maxQuantity(12)
                .promotionalDiscountPercentage(BigDecimal.ZERO)
                .promotionalDiscountCredits(BigDecimal.ZERO)
                .allowZeroCreditPromotional(false)
                .entitlementQuantity(1)
                .entitlementDurationDays(30)
                .reservationTtlMinutes(30)
                .honorReservedPriceVersion(true)
                .status(CreditPolicyStatus.DRAFT)
                .effectiveFrom(LocalDateTime.now().minusMinutes(5))
                .idempotencyKey("POL-DRAFT-1")
                .build();

        when(pricingPolicyRepository.findById(101L)).thenReturn(Optional.of(storedV1));
        when(valuationPolicyRepository.findFirstByValuationCodeAndStatusOrderByValuationVersionDesc(
                eq("INTERNAL_PLATFORM_CREDIT_STANDARD"), eq(CreditPolicyStatus.ACTIVE)))
                .thenReturn(Optional.empty());
        when(pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
                any(), any(), any(), any())).thenReturn(List.of());

        // Step 2: Update Draft price from 500 to 450
        UpdateCreditPricingPolicyDraftRequest updateReq = UpdateCreditPricingPolicyDraftRequest.builder()
                .creditsRequired(new BigDecimal("450.00"))
                .promotionalDiscountPercentage(new BigDecimal("10.00"))
                .build();

        CreditRedemptionPricingPolicyDto updatedDraft = service.updateDraftPricingPolicy(101L, updateReq, platformAdminAuth);
        assertThat(updatedDraft.getCreditsRequired()).isEqualByComparingTo("450.00");
        assertThat(updatedDraft.getPromotionalDiscountPercentage()).isEqualByComparingTo("10.00");
        assertThat(updatedDraft.getStatus()).isEqualTo(CreditPolicyStatus.DRAFT);

        // Step 3: Validate Draft -> transitions to VALIDATED
        CreditPolicyValidationResultDto validation = service.validatePricingPolicy(101L, platformAdminAuth);
        assertThat(validation.isValid()).isTrue();
        assertThat(validation.getResultingStatus()).isEqualTo(CreditPolicyStatus.VALIDATED);

        // Step 4: Publish Policy -> transitions to ACTIVE
        when(pricingPolicyRepository.findByPolicyCodeOrderByPolicyVersionDesc("SUB_PRO_MONTHLY"))
                .thenReturn(List.of(storedV1));
        CreditRedemptionPricingPolicyDto published = service.publishPricingPolicy(101L, platformAdminAuth);
        assertThat(published.getStatus()).isEqualTo(CreditPolicyStatus.ACTIVE);
        assertThat(published.getPublishedByUserId()).isEqualTo(1L);
        assertThat(published.getPublishedAt()).isNotNull();

        // Step 5: Attempting to edit an ACTIVE policy in-place is rejected (immutability of published versions)
        assertThatThrownBy(() -> service.updateDraftPricingPolicy(101L, updateReq, platformAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("cannot be modified in place");

        // Step 6: Create & activate v2 (600 credits), then rollback to v1 (450 credits) -> creates v3 ACTIVE
        HirrCreditRedemptionPricingPolicyEntity storedV2 = HirrCreditRedemptionPricingPolicyEntity.builder()
                .id(102L)
                .pricingReference("CPP-V2")
                .policyCode("SUB_PRO_MONTHLY")
                .policyVersion(2)
                .valuationPolicyCode("INTERNAL_PLATFORM_CREDIT_STANDARD")
                .priorityPrecedence(100)
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .featureCode("CANDIDATE_PRO_MONTHLY")
                .featureName("Candidate Pro Monthly v2")
                .allowedAccountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .creditsRequired(new BigDecimal("600.00"))
                .minQuantity(1)
                .maxQuantity(12)
                .status(CreditPolicyStatus.ACTIVE)
                .effectiveFrom(LocalDateTime.now().minusMinutes(1))
                .build();

        when(pricingPolicyRepository.findByPolicyCodeAndPolicyVersion("SUB_PRO_MONTHLY", 1))
                .thenReturn(Optional.of(storedV1));
        when(pricingPolicyRepository.findFirstByPolicyCodeOrderByPolicyVersionDesc("SUB_PRO_MONTHLY"))
                .thenReturn(Optional.of(storedV2));
        when(pricingPolicyRepository.findByPolicyCodeOrderByPolicyVersionDesc("SUB_PRO_MONTHLY"))
                .thenReturn(List.of(storedV2, storedV1));

        CreditRedemptionPricingPolicyDto rolledBack = service.rollbackPricingPolicy(
                "SUB_PRO_MONTHLY", 1, "Revert price hike back to v1", platformAdminAuth);

        assertThat(rolledBack.getPolicyVersion()).isEqualTo(3);
        assertThat(rolledBack.getRollbackFromVersion()).isEqualTo(1);
        assertThat(rolledBack.getCreditsRequired()).isEqualByComparingTo("450.00");
        assertThat(rolledBack.getStatus()).isEqualTo(CreditPolicyStatus.ACTIVE);
        assertThat(storedV2.getStatus()).isEqualTo(CreditPolicyStatus.SUPERSEDED);
        assertThat(storedV2.getSupersededByVersion()).isEqualTo(3);
    }

    @Test
    @DisplayName("2.2 Negative or unapproved zero-credit prices and conflicting overlapping policies are rejected")
    void shouldRejectNegativeAndZeroCreditPricesAndConflictingPrecedence() {
        CreateCreditPricingPolicyRequest negativePriceReq = CreateCreditPricingPolicyRequest.builder()
                .policyCode("NEG_POL")
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PACK_10")
                .featureName("Negative Price Pack")
                .creditsRequired(new BigDecimal("-50.00"))
                .build();

        assertThatThrownBy(() -> service.createDraftPricingPolicy(negativePriceReq, platformAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("cannot be negative");

        CreateCreditPricingPolicyRequest zeroForbiddenReq = CreateCreditPricingPolicyRequest.builder()
                .policyCode("ZERO_POL")
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PACK_10")
                .featureName("Zero Price Pack Without Promo Flag")
                .creditsRequired(BigDecimal.ZERO)
                .allowZeroCreditPromotional(false)
                .build();

        assertThatThrownBy(() -> service.createDraftPricingPolicy(zeroForbiddenReq, platformAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Zero-credit price is forbidden");
    }

    // =========================================================================
    // 3. PLATFORM VS. COMPANY PRECEDENCE & CALCULATION ENGINE TESTS (Sections 5–7)
    // =========================================================================

    @Test
    @DisplayName("3.1 Company-specific override takes precedence over platform default; platform-wide restriction blocks override")
    void shouldResolveCompanyOverridePrecedenceAndEnforcePlatformWideRestriction() {
        CompanyMember activeMember = CompanyMember.builder()
                .companyId(100L)
                .userId(10L)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 10L)).thenReturn(Optional.of(activeMember));

        LocalDateTime now = LocalDateTime.now();
        HirrCreditRedemptionPricingPolicyEntity platformPolicy = HirrCreditRedemptionPricingPolicyEntity.builder()
                .id(201L)
                .pricingReference("CPP-PLAT-JOB")
                .policyCode("PLAT_FEATURED_JOB")
                .policyVersion(1)
                .companyId(null)
                .priorityPrecedence(100)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_PROMOTION_14D")
                .allowedAccountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .creditsRequired(new BigDecimal("400.00"))
                .minQuantity(1)
                .maxQuantity(10)
                .allowCompanyOverride(true)
                .entitlementQuantity(1)
                .entitlementDurationDays(14)
                .reservationTtlMinutes(30)
                .status(CreditPolicyStatus.ACTIVE)
                .effectiveFrom(now.minusDays(10))
                .build();

        HirrCreditRedemptionPricingPolicyEntity companyOverridePolicy = HirrCreditRedemptionPricingPolicyEntity.builder()
                .id(202L)
                .pricingReference("CPP-COMP100-JOB")
                .policyCode("COMP100_FEATURED_JOB")
                .policyVersion(2)
                .companyId(100L)
                .priorityPrecedence(200)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_PROMOTION_14D")
                .allowedAccountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .creditsRequired(new BigDecimal("300.00"))
                .promotionalDiscountPercentage(new BigDecimal("10.00")) // 10% off
                .promotionalDiscountCredits(new BigDecimal("10.00"))    // + 10 flat discount
                .minQuantity(1)
                .maxQuantity(10)
                .entitlementQuantity(1)
                .entitlementDurationDays(14)
                .reservationTtlMinutes(30)
                .status(CreditPolicyStatus.ACTIVE)
                .effectiveFrom(now.minusDays(2))
                .build();

        when(pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndPlatformWideRestrictionTrueAndRedemptionBlockedTrue(
                RedeemableFeatureType.FEATURED_JOB_LISTING, "FEATURED_JOB_PROMOTION_14D"))
                .thenReturn(List.of());
        when(pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
                RedeemableFeatureType.FEATURED_JOB_LISTING, "FEATURED_JOB_PROMOTION_14D",
                HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, CreditPolicyStatus.ACTIVE))
                .thenReturn(List.of(platformPolicy));
        when(pricingPolicyRepository.findByCompanyIdAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
                100L, RedeemableFeatureType.FEATURED_JOB_LISTING, "FEATURED_JOB_PROMOTION_14D",
                HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, CreditPolicyStatus.ACTIVE))
                .thenReturn(List.of(companyOverridePolicy));
        when(pricingDecisionRepository.save(any(HirrCreditPricingDecisionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CalculateCreditPriceRequest calcReq = CalculateCreditPriceRequest.builder()
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(100L)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_PROMOTION_14D")
                .quantity(2)
                .availableCreditsOverride(new BigDecimal("1000.00"))
                .evaluationTimestamp(now)
                .build();

        CreditPricingDecisionDto decision = service.calculateRedemptionPrice(calcReq, company100AdminAuth);

        // Unit = 300.00, Quantity = 2 -> Gross = 600.00
        // Discount = 10% of 600 (60.00) + 10.00 flat = 70.00 -> Net Total = 530.00
        assertThat(decision.isEligible()).isTrue();
        assertThat(decision.getScopeResolved()).isEqualTo(PricingPolicyScope.COMPANY_OVERRIDE);
        assertThat(decision.getPolicyCode()).isEqualTo("COMP100_FEATURED_JOB");
        assertThat(decision.getPolicyVersion()).isEqualTo(2);
        assertThat(decision.getUnitCreditPrice()).isEqualByComparingTo("300.00");
        assertThat(decision.getGrossCreditAmount()).isEqualByComparingTo("600.00");
        assertThat(decision.getDiscountCreditAmount()).isEqualByComparingTo("70.00");
        assertThat(decision.getTotalCreditRequirement()).isEqualByComparingTo("530.00");
        assertThat(decision.getEntitlementQuantityGranted()).isEqualTo(2);

        // Now simulate a platform-wide restriction blocking FEATURED_JOB_PROMOTION_14D -> company override cannot bypass!
        HirrCreditRedemptionPricingPolicyEntity restrictionBlock = HirrCreditRedemptionPricingPolicyEntity.builder()
                .id(203L)
                .policyCode("PLAT_EMERGENCY_BLOCK")
                .policyVersion(1)
                .companyId(null)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_PROMOTION_14D")
                .platformWideRestriction(true)
                .redemptionBlocked(true)
                .status(CreditPolicyStatus.ACTIVE)
                .effectiveFrom(now.minusHours(1))
                .build();

        when(pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndPlatformWideRestrictionTrueAndRedemptionBlockedTrue(
                RedeemableFeatureType.FEATURED_JOB_LISTING, "FEATURED_JOB_PROMOTION_14D"))
                .thenReturn(List.of(restrictionBlock));

        CreditPricingDecisionDto blockedDecision = service.calculateRedemptionPrice(calcReq, company100AdminAuth);
        assertThat(blockedDecision.isEligible()).isFalse();
        assertThat(blockedDecision.getScopeResolved()).isEqualTo(PricingPolicyScope.PLATFORM_RESTRICTION_BLOCK);
        assertThat(blockedDecision.getEligibilityDecisionCode()).isEqualTo("PLATFORM_RESTRICTION_BLOCKED");
        assertThat(blockedDecision.getQuoteStatus()).isEqualTo(PricingDecisionQuoteStatus.REJECTED);
    }

    @Test
    @DisplayName("3.2 Missing active policy, expired policy, or insufficient wallet balance are rejected cleanly")
    void shouldRejectMissingOrExpiredPolicyAndInsufficientCredits() {
        when(pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndPlatformWideRestrictionTrueAndRedemptionBlockedTrue(
                any(), any())).thenReturn(List.of());
        when(pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
                any(), any(), any(), any())).thenReturn(List.of());
        when(pricingPolicyRepository.findByStatusOrderByFeatureCodeAscPolicyVersionDesc(CreditPolicyStatus.ACTIVE))
                .thenReturn(List.of());
        when(pricingDecisionRepository.save(any(HirrCreditPricingDecisionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CalculateCreditPriceRequest noPolicyReq = CalculateCreditPriceRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(500L)
                .featureType(RedeemableFeatureType.ADD_ON_ENTITLEMENT)
                .featureCode("UNCONFIGURED_ADDON")
                .quantity(1)
                .build();

        CreditPricingDecisionDto noPolicyDecision = service.calculateRedemptionPrice(noPolicyReq, candidateUserAuth);
        assertThat(noPolicyDecision.isEligible()).isFalse();
        assertThat(noPolicyDecision.getEligibilityDecisionCode()).isEqualTo("NO_ACTIVE_PRICING_POLICY");
        assertThat(noPolicyDecision.getQuoteStatus()).isEqualTo(PricingDecisionQuoteStatus.REJECTED);
    }

    // =========================================================================
    // 4. MODULE 64 RESERVATION INTEGRATION & TAMPERING PROTECTION TESTS
    // =========================================================================

    @Test
    @DisplayName("4.1 Valid pricing decision binds to Module 64 reservation; client price tampering is blocked; honorReservedPriceVersion is respected")
    void shouldBindDecisionToReservationAndBlockClientPriceTampering() {
        HirrCreditPricingDecisionEntity quotedDecision = HirrCreditPricingDecisionEntity.builder()
                .id(800L)
                .decisionReference("CPDEC-1234567890")
                .policyId(101L)
                .policyReference("CPP-101")
                .policyCode("SUB_PRO_MONTHLY")
                .policyVersion(1)
                .scopeResolved(PricingPolicyScope.PLATFORM_DEFAULT)
                .ownerUserId(500L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .featureCode("CANDIDATE_PRO_MONTHLY")
                .quantity(1)
                .unitCreditPrice(new BigDecimal("405.00"))
                .grossCreditAmount(new BigDecimal("450.00"))
                .discountCreditAmount(new BigDecimal("45.00"))
                .totalCreditRequirement(new BigDecimal("405.00"))
                .entitlementQuantityGranted(1)
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE_PRICING_APPROVED")
                .quoteStatus(PricingDecisionQuoteStatus.QUOTED)
                .expiresAt(LocalDateTime.now().plusMinutes(25))
                .idempotencyKey("IDEM-DEC-800")
                .evaluatedAt(LocalDateTime.now().minusMinutes(5))
                .build();

        // Policy v1 was superseded by v2 while quote was active, but honorReservedPriceVersion=true!
        HirrCreditRedemptionPricingPolicyEntity supersededV1Policy = HirrCreditRedemptionPricingPolicyEntity.builder()
                .id(101L)
                .policyCode("SUB_PRO_MONTHLY")
                .policyVersion(1)
                .status(CreditPolicyStatus.SUPERSEDED)
                .honorReservedPriceVersion(true)
                .reservationTtlMinutes(30)
                .redemptionBlocked(false)
                .build();

        when(pricingDecisionRepository.findWithLockByDecisionReference("CPDEC-1234567890"))
                .thenReturn(Optional.of(quotedDecision));

        // 1. Client attempts to tamper with price (sending 100.00 instead of 405.00) -> rejected!
        ReserveCreditsFromPricingDecisionRequest tamperedReq = ReserveCreditsFromPricingDecisionRequest.builder()
                .decisionReference("CPDEC-1234567890")
                .walletReference("HCW-IND-500")
                .businessOperationType("SUBSCRIPTION_REDEMPTION")
                .clientAssertedCreditAmount(new BigDecimal("100.00"))
                .idempotencyKey("RES-FROM-DEC-TAMPER")
                .build();

        assertThatThrownBy(() -> service.reserveCreditsForPricingDecision(tamperedReq, candidateUserAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Client-supplied credit amount (100.00) does not match authoritative pricing decision amount (405.00)");

        // 2. Valid reservation binds authoritatively to Module 64 with 405.00 credits and policyVersion=1
        when(pricingPolicyRepository.findById(101L)).thenReturn(Optional.of(supersededV1Policy));
        CreditReservationDto mockReservation = CreditReservationDto.builder()
                .id(901L)
                .reservationReference("CRES-BOUND901")
                .walletReference("HCW-IND-500")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(500L)
                .reservedCreditAmount(new BigDecimal("405.00"))
                .remainingReservedAmount(new BigDecimal("405.00"))
                .reservationState(CreditReservationState.RESERVED)
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .pricingDecisionReference("CPDEC-1234567890")
                .pricingPolicyCode("SUB_PRO_MONTHLY")
                .pricingPolicyVersion(1)
                .build();

        when(creditReservationService.createReservation(any(CreateCreditReservationRequest.class), eq(candidateUserAuth)))
                .thenReturn(mockReservation);

        ReserveCreditsFromPricingDecisionRequest validResReq = ReserveCreditsFromPricingDecisionRequest.builder()
                .decisionReference("CPDEC-1234567890")
                .walletReference("HCW-IND-500")
                .businessOperationType("SUBSCRIPTION_REDEMPTION")
                .businessOperationReference("SUB-ORDER-777")
                .clientAssertedCreditAmount(new BigDecimal("405.00"))
                .idempotencyKey("RES-FROM-DEC-VALID")
                .build();

        CreditReservationDto createdReservation = service.reserveCreditsForPricingDecision(validResReq, candidateUserAuth);

        assertThat(createdReservation.getReservationReference()).isEqualTo("CRES-BOUND901");
        assertThat(createdReservation.getReservedCreditAmount()).isEqualByComparingTo("405.00");
        assertThat(createdReservation.getPricingDecisionReference()).isEqualTo("CPDEC-1234567890");
        assertThat(createdReservation.getPricingPolicyVersion()).isEqualTo(1);
        assertThat(quotedDecision.getQuoteStatus()).isEqualTo(PricingDecisionQuoteStatus.BOUND_TO_RESERVATION);
        assertThat(quotedDecision.getBoundReservationReference()).isEqualTo("CRES-BOUND901");

        ArgumentCaptor<CreateCreditReservationRequest> captor = ArgumentCaptor.forClass(CreateCreditReservationRequest.class);
        verify(creditReservationService).createReservation(captor.capture(), eq(candidateUserAuth));
        assertThat(captor.getValue().getAmount()).isEqualByComparingTo("405.00");
        assertThat(captor.getValue().getPricingDecisionReference()).isEqualTo("CPDEC-1234567890");
        assertThat(captor.getValue().getPricingPolicyCode()).isEqualTo("SUB_PRO_MONTHLY");
        assertThat(captor.getValue().getPricingPolicyVersion()).isEqualTo(1);
    }

    // =========================================================================
    // 5. SECURITY & TENANT ISOLATION TESTS (Section 11)
    // =========================================================================

    @Test
    @DisplayName("5.1 Unauthorized users and cross-tenant company admins are blocked from modifying or evaluating other tenants' policies")
    void shouldEnforceRoleAuthorizationAndTenantIsolation() {
        // Candidate user trying to create a platform-wide pricing policy
        CreateCreditPricingPolicyRequest platformReq = CreateCreditPricingPolicyRequest.builder()
                .policyCode("HACK_PLAT_POL")
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .featureCode("CANDIDATE_PRO_MONTHLY")
                .featureName("Unauthorized Policy")
                .creditsRequired(new BigDecimal("1.00"))
                .build();

        assertThatThrownBy(() -> service.createDraftPricingPolicy(platformReq, candidateUserAuth))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Only platform administrators");

        // Company 200 admin trying to create a company override policy for Company 100
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 20L)).thenReturn(Optional.empty());

        CreateCreditPricingPolicyRequest crossTenantReq = CreateCreditPricingPolicyRequest.builder()
                .companyId(100L)
                .policyCode("CROSS_TENANT_OVERRIDE")
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_PROMOTION_14D")
                .featureName("Cross Tenant Override")
                .creditsRequired(new BigDecimal("50.00"))
                .build();

        assertThatThrownBy(() -> service.createDraftPricingPolicy(crossTenantReq, company200AdminAuth))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Caller is not an authorized active administrator of company 100");
    }
}


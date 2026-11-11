package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditRedemptionPricingPolicyEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditRewardPolicyEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.model.CreditAccountOwnerRef;
import com.hyrrapp.modules.referral.credits.model.FeatureRedemptionContractSpec;
import com.hyrrapp.modules.referral.credits.model.HirrCreditsQuantity;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRedemptionPricingPolicyRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRewardPolicyRepository;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditsDomainRuleServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.model.RewardMilestone;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HirrCreditsDomainRuleServiceTest {

    @Mock
    private HirrCreditRewardPolicyRepository rewardPolicyRepository;

    @Mock
    private HirrCreditRedemptionPricingPolicyRepository pricingPolicyRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private HirrCreditsDomainRuleServiceImpl service;

    private Authentication platformAdminAuth;
    private Authentication companyAdminAuth;
    private Authentication candidateUserAuth;

    @BeforeEach
    void setUp() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        platformAdminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        UserPrincipal companyAdminPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("hr@acme.com")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
        companyAdminAuth = new UsernamePasswordAuthenticationToken(companyAdminPrincipal, null, companyAdminPrincipal.getAuthorities());

        UserPrincipal candidatePrincipal = UserPrincipal.builder()
                .id(100L)
                .email("referrer@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        candidateUserAuth = new UsernamePasswordAuthenticationToken(candidatePrincipal, null, candidatePrincipal.getAuthorities());
    }

    // =========================================================================
    // 1. Domain Overview & Feature Redemption Contracts
    // =========================================================================

    @Test
    @DisplayName("1.1 Overview explicitly defines all 8 concepts and forbids monetary equivalence & cash withdrawals")
    void shouldReturnCompleteDomainOverview() {
        HirrCreditsDomainOverviewDto overview = service.getCreditsDomainOverview();

        assertThat(overview.getModuleNumber()).isEqualTo(56);
        assertThat(overview.isMonetaryEquivalenceForbidden()).isTrue();
        assertThat(overview.isCashWithdrawalsForbidden()).isTrue();
        assertThat(overview.isCrossAccountTransfersForbiddenByDefault()).isTrue();
        assertThat(overview.isCompanyMonetaryAccountingPreserved()).isTrue();
        assertThat(overview.getConceptDefinitions()).hasSize(8);
        assertThat(overview.getFeatureRedemptionContracts()).hasSizeGreaterThanOrEqualTo(5);

        for (FeatureRedemptionContractSpec contract : overview.getFeatureRedemptionContracts()) {
            assertThat(contract.getFeatureCode()).isNotBlank();
            assertThat(contract.getAuthoritativeActivationService()).isNotBlank();
            assertThat(contract.getIdempotencyKeyStrategy()).isNotBlank();
            assertThat(contract.getFailureRecoveryProcess()).isNotBlank();
        }
    }

    // =========================================================================
    // 2. Reward Eligibility Tests (Section 19.1)
    // =========================================================================

    @Test
    @DisplayName("2.1 Eligible referral with active policy and retention period places Hirr Credits in PENDING state")
    void shouldEvaluateEligibleReferralAsPendingWhenRetentionRequired() {
        HirrCreditRewardPolicyEntity policy = HirrCreditRewardPolicyEntity.builder()
                .id(501L)
                .policyReference("CRP-100-V1")
                .companyId(100L)
                .campaignId(200L)
                .policyCode("ENG_HIRE_CREDITS")
                .policyVersion(2)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .targetAccountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .baseCreditQuantity(new BigDecimal("1000.00"))
                .hiringCreditQuantity(new BigDecimal("1200.00"))
                .interviewMicroCreditQuantity(new BigDecimal("150.00"))
                .maxCreditCap(new BigDecimal("1500.00"))
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .retentionDays(90)
                .expirationDays(365)
                .status(CreditPolicyStatus.ACTIVE)
                .build();

        when(rewardPolicyRepository.findByPolicyReference("CRP-100-V1")).thenReturn(Optional.of(policy));

        EvaluateCreditRewardEligibilityRequest req = EvaluateCreditRewardEligibilityRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(300L)
                .referrerUserId(100L)
                .candidateUserId(250L)
                .policyReference("CRP-100-V1")
                .achievedMilestone(RewardMilestone.CANDIDATE_HIRED)
                .campaignActive(true)
                .retentionSatisfied(false)
                .build();

        CreditRewardEligibilityDecisionDto decision = service.evaluateRewardEligibility(req, companyAdminAuth);

        assertThat(decision.isEligible()).isTrue();
        assertThat(decision.getRecommendedState()).isEqualTo(CreditRewardLifecycleState.PENDING);
        assertThat(decision.getRewardUnitType()).isEqualTo(RewardUnitType.HIRR_CREDITS);
        assertThat(decision.getApprovedCreditQuantity()).isEqualByComparingTo("1200.00");
        assertThat(decision.getBoundPolicyVersion()).isEqualTo(2);
        assertThat(decision.getDecisionCode()).isEqualTo("ELIGIBLE_PENDING_RETENTION");
        assertThat(decision.getRuleViolations()).isEmpty();
    }

    @Test
    @DisplayName("2.2 Ineligible referral: self-referral and inactive campaign are rejected")
    void shouldRejectSelfReferralAndInactiveCampaign() {
        EvaluateCreditRewardEligibilityRequest req = EvaluateCreditRewardEligibilityRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(301L)
                .referrerUserId(100L)
                .candidateUserId(100L) // Self-referral!
                .campaignActive(false)
                .requestedCreditQuantity(new BigDecimal("500.00"))
                .build();

        CreditRewardEligibilityDecisionDto decision = service.evaluateRewardEligibility(req, companyAdminAuth);

        assertThat(decision.isEligible()).isFalse();
        assertThat(decision.getRecommendedState()).isEqualTo(CreditRewardLifecycleState.CANCELLED);
        assertThat(decision.getApprovedCreditQuantity()).isEqualByComparingTo("0.00");
        assertThat(decision.getRuleViolations())
                .anyMatch(v -> v.contains("ERR_SELF_REFERRAL_DISALLOWED"))
                .anyMatch(v -> v.contains("ERR_CAMPAIGN_INACTIVE"));
    }

    @Test
    @DisplayName("2.3 Duplicate recruitment event and repeated reward approval are rejected")
    void shouldRejectDuplicateEventAndRepeatedApproval() {
        EvaluateCreditRewardEligibilityRequest req = EvaluateCreditRewardEligibilityRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(302L)
                .referrerUserId(100L)
                .candidateUserId(250L)
                .sourceEventId("EVT-999")
                .duplicateEventDetected(true)
                .alreadyApprovedForMilestone(true)
                .achievedMilestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        CreditRewardEligibilityDecisionDto decision = service.evaluateRewardEligibility(req, companyAdminAuth);

        assertThat(decision.isEligible()).isFalse();
        assertThat(decision.getRuleViolations())
                .anyMatch(v -> v.contains("ERR_DUPLICATE_RECRUITMENT_EVENT"))
                .anyMatch(v -> v.contains("ERR_REPEATED_REWARD_APPROVAL"));
    }

    @Test
    @DisplayName("2.4 Expired reward policy or mismatched tenant policy is rejected")
    void shouldRejectExpiredRewardPolicy() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 8, 10, 0);
        HirrCreditRewardPolicyEntity expiredPolicy = HirrCreditRewardPolicyEntity.builder()
                .id(502L)
                .policyReference("CRP-EXPIRED")
                .companyId(100L)
                .policyCode("OLD_POLICY")
                .policyVersion(1)
                .status(CreditPolicyStatus.ACTIVE)
                .effectiveFrom(now.minusDays(60))
                .effectiveTo(now.minusDays(1))
                .baseCreditQuantity(new BigDecimal("500.00"))
                .hiringCreditQuantity(new BigDecimal("500.00"))
                .interviewMicroCreditQuantity(BigDecimal.ZERO)
                .build();

        when(rewardPolicyRepository.findByPolicyReference("CRP-EXPIRED")).thenReturn(Optional.of(expiredPolicy));

        EvaluateCreditRewardEligibilityRequest req = EvaluateCreditRewardEligibilityRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(303L)
                .referrerUserId(100L)
                .candidateUserId(250L)
                .policyReference("CRP-EXPIRED")
                .evaluationTimestamp(now)
                .build();

        CreditRewardEligibilityDecisionDto decision = service.evaluateRewardEligibility(req, companyAdminAuth);

        assertThat(decision.isEligible()).isFalse();
        assertThat(decision.getRuleViolations()).anyMatch(v -> v.contains("ERR_REWARD_POLICY_EXPIRED"));
    }

    @Test
    @DisplayName("2.5 Fraud-open suspends reward in SUSPENDED_FRAUD_REVIEW; confirmed fraud disqualifies permanently")
    void shouldSuspendOnFraudInvestigationAndDisqualifyOnConfirmedFraud() {
        EvaluateCreditRewardEligibilityRequest openFraudReq = EvaluateCreditRewardEligibilityRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(304L)
                .referrerUserId(100L)
                .candidateUserId(250L)
                .requestedCreditQuantity(new BigDecimal("800.00"))
                .fraudInvestigationOpen(true)
                .fraudConfirmed(false)
                .build();

        CreditRewardEligibilityDecisionDto suspended = service.evaluateRewardEligibility(openFraudReq, companyAdminAuth);
        assertThat(suspended.isEligible()).isTrue();
        assertThat(suspended.getRecommendedState()).isEqualTo(CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW);
        assertThat(suspended.getDecisionCode()).isEqualTo("SUSPENDED_FOR_FRAUD_INVESTIGATION");

        EvaluateCreditRewardEligibilityRequest confirmedFraudReq = EvaluateCreditRewardEligibilityRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(304L)
                .referrerUserId(100L)
                .candidateUserId(250L)
                .requestedCreditQuantity(new BigDecimal("800.00"))
                .fraudConfirmed(true)
                .build();

        CreditRewardEligibilityDecisionDto disqualified = service.evaluateRewardEligibility(confirmedFraudReq, companyAdminAuth);
        assertThat(disqualified.isEligible()).isFalse();
        assertThat(disqualified.getRecommendedState()).isEqualTo(CreditRewardLifecycleState.CANCELLED);
        assertThat(disqualified.getDecisionCode()).isEqualTo("FRAUD_DISQUALIFIED");
    }

    // =========================================================================
    // 3. Credit Domain Invariants Tests (Section 19.2)
    // =========================================================================

    @Test
    @DisplayName("3.1 Credit quantity validation rejects negative, excessive scale, and currency unit labels")
    void shouldEnforceCreditQuantityAndSeparationFromMonetaryCurrencies() {
        assertThatThrownBy(() -> HirrCreditsQuantity.of(new BigDecimal("-10.00")))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("cannot be negative");

        assertThatThrownBy(() -> HirrCreditsQuantity.of(new BigDecimal("10.125")))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("cannot exceed 2 decimal places");

        assertThatThrownBy(() -> HirrCreditsQuantity.assertUnitIsNotCurrencyCode("INR"))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Monetary currency code or symbol 'INR' cannot be used as a Hirr Credits unit");

        ValidateCreditTransactionRequest currencyConflationReq = ValidateCreditTransactionRequest.builder()
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .creditQuantity(new BigDecimal("500.00"))
                .unitLabel("USD")
                .idempotencyKey("IDEM-CURR-1")
                .build();

        CreditTransactionValidationResultDto res = service.validateCreditTransaction(currencyConflationReq, candidateUserAuth);
        assertThat(res.isValid()).isFalse();
        assertThat(res.getErrorCode()).isEqualTo("ERR_MONETARY_CURRENCY_CONFLATION");
    }

    @Test
    @DisplayName("3.2 Account ownership validation prevents co-mingling individual and company accounts")
    void shouldValidateAccountOwnershipAndPreventCrossOwnershipConflation() {
        assertThatThrownBy(() -> CreditAccountOwnerRef.of(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 100L, 50L))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("must not be bound to a companyId");

        assertThatThrownBy(() -> CreditAccountOwnerRef.of(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, 100L, null))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("COMPANY_CREDIT_ACCOUNT requires a valid positive companyId");
    }

    @Test
    @DisplayName("3.3 Invalid credit state transitions and unauthorized administrative adjustments are rejected")
    void shouldRejectInvalidStateTransitionAndUnauthorizedAdminAdjustment() {
        ValidateCreditTransactionRequest invalidTransitionReq = ValidateCreditTransactionRequest.builder()
                .transactionType(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .creditQuantity(new BigDecimal("200.00"))
                .currentAvailableCredits(new BigDecimal("100.00"))
                .currentLifecycleState(CreditRewardLifecycleState.EXPIRED)
                .targetLifecycleState(CreditRewardLifecycleState.AVAILABLE) // Terminal EXPIRED cannot transition to AVAILABLE
                .idempotencyKey("IDEM-TX-2")
                .build();

        // Candidate attempting ADMINISTRATIVE_CREDIT_ADJUSTMENT + invalid state transition
        CreditTransactionValidationResultDto res = service.validateCreditTransaction(invalidTransitionReq, candidateUserAuth);
        assertThat(res.isValid()).isFalse();
        assertThat(res.getViolations())
                .anyMatch(v -> v.contains("ERR_UNAUTHORIZED_CREDIT_ADJUSTMENT"))
                .anyMatch(v -> v.contains("ERR_INVALID_CREDIT_STATE_TRANSITION"));
    }

    // =========================================================================
    // 4. Redemption Rules Tests (Section 19.3)
    // =========================================================================

    @Test
    @DisplayName("4.1 Valid redemption request succeeds and consumes reserved credits")
    void shouldApproveValidCreditRedemption() {
        EvaluateCreditRedemptionRequest req = EvaluateCreditRedemptionRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PARSING_PACK_10")
                .availableCredits(new BigDecimal("350.00"))
                .targetFeatureEligible(true)
                .idempotencyKey("RED-100-1")
                .build();

        CreditRedemptionEvaluationDto eval = service.evaluateRedemptionRules(req, candidateUserAuth);

        assertThat(eval.isApproved()).isTrue();
        assertThat(eval.getReservationState()).isEqualTo(CreditReservationState.CONSUMED);
        assertThat(eval.getCreditsRequired()).isEqualByComparingTo("100.00");
        assertThat(eval.getRemainingAvailableCredits()).isEqualByComparingTo("250.00");
        assertThat(eval.getDecisionCode()).isEqualTo("REDEMPTION_APPROVED");
    }

    @Test
    @DisplayName("4.2 Insufficient available credits, duplicate redemption, and invalid feature entitlement are rejected")
    void shouldRejectInsufficientCreditsDuplicateAndIneligibleFeature() {
        EvaluateCreditRedemptionRequest insufficientReq = EvaluateCreditRedemptionRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .featureCode("CANDIDATE_PRO_MONTHLY")
                .availableCredits(new BigDecimal("200.00")) // Requires 500.00
                .idempotencyKey("RED-INSUFF-1")
                .build();

        CreditRedemptionEvaluationDto insuffEval = service.evaluateRedemptionRules(insufficientReq, candidateUserAuth);
        assertThat(insuffEval.isApproved()).isFalse();
        assertThat(insuffEval.getDecisionCode()).isEqualTo("INSUFFICIENT_AVAILABLE_CREDITS");

        EvaluateCreditRedemptionRequest duplicateReq = EvaluateCreditRedemptionRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PARSING_PACK_10")
                .availableCredits(new BigDecimal("500.00"))
                .duplicateRedemptionRequest(true)
                .idempotencyKey("RED-DUP-1")
                .build();

        CreditRedemptionEvaluationDto dupEval = service.evaluateRedemptionRules(duplicateReq, candidateUserAuth);
        assertThat(dupEval.isApproved()).isFalse();
        assertThat(dupEval.getDecisionCode()).isEqualTo("DUPLICATE_REDEMPTION_REJECTED");

        EvaluateCreditRedemptionRequest ineligibleFeatureReq = EvaluateCreditRedemptionRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PARSING_PACK_10")
                .availableCredits(new BigDecimal("500.00"))
                .targetFeatureEligible(false)
                .idempotencyKey("RED-INELIG-1")
                .build();

        CreditRedemptionEvaluationDto ineligEval = service.evaluateRedemptionRules(ineligibleFeatureReq, candidateUserAuth);
        assertThat(ineligEval.isApproved()).isFalse();
        assertThat(ineligEval.getDecisionCode()).isEqualTo("FEATURE_ENTITLEMENT_INELIGIBLE");
    }

    @Test
    @DisplayName("4.3 Unauthorized account access and cross-type redemption (individual redeeming company feature) are rejected")
    void shouldRejectUnauthorizedAccountAndCrossAccountTypeFeatureRedemption() {
        // Candidate 100 trying to redeem from User 999's account
        EvaluateCreditRedemptionRequest unauthorizedUserReq = EvaluateCreditRedemptionRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(999L)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PARSING_PACK_10")
                .availableCredits(new BigDecimal("500.00"))
                .idempotencyKey("RED-UNAUTH-1")
                .build();

        assertThatThrownBy(() -> service.evaluateRedemptionRules(unauthorizedUserReq, candidateUserAuth))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Cannot redeem credits from another user's individual credit account");

        // Candidate 100 trying to redeem a COMPANY_CREDIT_ACCOUNT feature (FEATURED_JOB_PROMOTION_14D)
        EvaluateCreditRedemptionRequest crossTypeReq = EvaluateCreditRedemptionRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_PROMOTION_14D")
                .availableCredits(new BigDecimal("1000.00"))
                .idempotencyKey("RED-CROSS-1")
                .build();

        CreditRedemptionEvaluationDto crossEval = service.evaluateRedemptionRules(crossTypeReq, candidateUserAuth);
        assertThat(crossEval.isApproved()).isFalse();
        assertThat(crossEval.getDecisionCode()).isEqualTo("INCOMPATIBLE_ACCOUNT_TYPE");
    }

    @Test
    @DisplayName("4.4 Failed activation recovery releases reserved credits; reserved pricing policy version is honored")
    void shouldReleaseReservedCreditsOnActivationFailureAndHonorReservedPolicyVersion() {
        EvaluateCreditRedemptionRequest failedActivationReq = EvaluateCreditRedemptionRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .featureType(RedeemableFeatureType.PROFILE_ENRICHMENT)
                .featureCode("AI_RESUME_INSIGHTS_UNLOCK")
                .availableCredits(new BigDecimal("300.00"))
                .simulatedActivationFailure(true)
                .idempotencyKey("RED-FAIL-ACT-1")
                .build();

        CreditRedemptionEvaluationDto failedEval = service.evaluateRedemptionRules(failedActivationReq, candidateUserAuth);
        assertThat(failedEval.isApproved()).isFalse();
        assertThat(failedEval.getReservationState()).isEqualTo(CreditReservationState.RELEASED);
        assertThat(failedEval.getRemainingAvailableCredits()).isEqualByComparingTo("300.00");
        assertThat(failedEval.getDecisionCode()).isEqualTo("ACTIVATION_FAILED_RESERVATION_RELEASED");

        // Reserved pricing policy version consistency test
        HirrCreditRedemptionPricingPolicyEntity v1Policy = HirrCreditRedemptionPricingPolicyEntity.builder()
                .id(701L)
                .policyCode("RESUME_PACK_PRICE")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PARSING_PACK_10")
                .allowedAccountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .creditsRequired(new BigDecimal("80.00")) // Old reserved v1 price was 80 credits
                .entitlementQuantity(10)
                .honorReservedPriceVersion(true)
                .status(CreditPolicyStatus.SUPERSEDED)
                .build();

        when(pricingPolicyRepository.findByPolicyCodeAndPolicyVersion("RESUME_PACK_PRICE", 1))
                .thenReturn(Optional.of(v1Policy));

        EvaluateCreditRedemptionRequest reservedVersionReq = EvaluateCreditRedemptionRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PARSING_PACK_10")
                .pricingPolicyCode("RESUME_PACK_PRICE")
                .reservedPolicyVersion(1)
                .availableCredits(new BigDecimal("90.00"))
                .idempotencyKey("RED-VER-1")
                .build();

        CreditRedemptionEvaluationDto verEval = service.evaluateRedemptionRules(reservedVersionReq, candidateUserAuth);
        assertThat(verEval.isApproved()).isTrue();
        assertThat(verEval.getAppliedPolicyVersion()).isEqualTo(1);
        assertThat(verEval.getCreditsRequired()).isEqualByComparingTo("80.00");
        assertThat(verEval.getRemainingAvailableCredits()).isEqualByComparingTo("10.00");
    }

    // =========================================================================
    // 5. Reversal and Expiration Rules Tests (Section 19.4)
    // =========================================================================

    @Test
    @DisplayName("5.1 Cancellation before credit availability cancels pending reward without touching available balance")
    void shouldCancelPendingRewardBeforeAvailability() {
        EvaluateCreditReversalRequest req = EvaluateCreditReversalRequest.builder()
                .companyId(100L)
                .referralSubmissionId(500L)
                .beneficiaryUserId(100L)
                .currentRewardState(CreditRewardLifecycleState.PENDING)
                .reversalReason(CreditReversalReasonType.EARLY_EMPLOYMENT_TERMINATION)
                .originalCreditQuantity(new BigDecimal("1000.00"))
                .currentAvailableCredits(new BigDecimal("200.00"))
                .build();

        CreditReversalDecisionDto decision = service.evaluateReversalAndCompensation(req, companyAdminAuth);

        assertThat(decision.getDisposition()).isEqualTo(CreditReversalDisposition.CANCEL_PENDING_REWARD);
        assertThat(decision.getNextRewardState()).isEqualTo(CreditRewardLifecycleState.CANCELLED);
        assertThat(decision.getProjectedAvailableBalance()).isEqualByComparingTo("200.00");
        assertThat(decision.isCompanyMonetaryEscrowReversalRequired()).isTrue();
    }

    @Test
    @DisplayName("5.2 Reversal after availability and reversal after redemption (no negative balance by default)")
    void shouldHandleReversalAfterAvailabilityAndAfterRedemption() {
        // Full balance available -> reverse immediately
        EvaluateCreditReversalRequest availReq = EvaluateCreditReversalRequest.builder()
                .companyId(100L)
                .referralSubmissionId(501L)
                .beneficiaryUserId(100L)
                .currentRewardState(CreditRewardLifecycleState.AVAILABLE)
                .reversalReason(CreditReversalReasonType.EARLY_EMPLOYMENT_TERMINATION)
                .originalCreditQuantity(new BigDecimal("1000.00"))
                .currentAvailableCredits(new BigDecimal("1200.00"))
                .alreadyRedeemedCredits(BigDecimal.ZERO)
                .build();

        CreditReversalDecisionDto availDecision = service.evaluateReversalAndCompensation(availReq, companyAdminAuth);
        assertThat(availDecision.getDisposition()).isEqualTo(CreditReversalDisposition.REVERSE_AVAILABLE_CREDITS);
        assertThat(availDecision.getCreditsReversedImmediately()).isEqualByComparingTo("1000.00");
        assertThat(availDecision.getProjectedAvailableBalance()).isEqualByComparingTo("200.00");

        // Partially redeemed -> reverse available portion (300) and flag 700 unrecovered without negative balance
        EvaluateCreditReversalRequest redeemedReq = EvaluateCreditReversalRequest.builder()
                .companyId(100L)
                .referralSubmissionId(502L)
                .beneficiaryUserId(100L)
                .currentRewardState(CreditRewardLifecycleState.REDEEMED)
                .reversalReason(CreditReversalReasonType.CONFIRMED_FRAUD)
                .originalCreditQuantity(new BigDecimal("1000.00"))
                .currentAvailableCredits(new BigDecimal("300.00"))
                .alreadyRedeemedCredits(new BigDecimal("700.00"))
                .allowNegativeBalancePolicy(false)
                .build();

        CreditReversalDecisionDto redeemedDecision = service.evaluateReversalAndCompensation(redeemedReq, companyAdminAuth);
        assertThat(redeemedDecision.getDisposition()).isEqualTo(CreditReversalDisposition.PARTIAL_REVERSE_AND_FLAG_RECOVERY_RESTRICTION);
        assertThat(redeemedDecision.getCreditsReversedImmediately()).isEqualByComparingTo("300.00");
        assertThat(redeemedDecision.getUnrecoveredRedeemedCredits()).isEqualByComparingTo("700.00");
        assertThat(redeemedDecision.getProjectedAvailableBalance()).isEqualByComparingTo("0.00");
        assertThat(redeemedDecision.isAccountRecoveryRestrictionApplied()).isTrue();
        assertThat(redeemedDecision.isAccountFrozenForFraud()).isTrue();
    }

    @Test
    @DisplayName("5.3 Reversal involving expired credits and repeated reversal events are handled idempotently")
    void shouldHandleExpiredCreditsAndIdempotentRepeatedReversal() {
        EvaluateCreditReversalRequest expiredReq = EvaluateCreditReversalRequest.builder()
                .companyId(100L)
                .referralSubmissionId(503L)
                .beneficiaryUserId(100L)
                .currentRewardState(CreditRewardLifecycleState.EXPIRED)
                .reversalReason(CreditReversalReasonType.RECRUITMENT_LIFECYCLE_REVERSAL)
                .originalCreditQuantity(new BigDecimal("500.00"))
                .currentAvailableCredits(new BigDecimal("100.00"))
                .alreadyExpiredCredits(new BigDecimal("500.00"))
                .build();

        CreditReversalDecisionDto expiredDecision = service.evaluateReversalAndCompensation(expiredReq, companyAdminAuth);
        assertThat(expiredDecision.getDisposition()).isEqualTo(CreditReversalDisposition.EXPIRED_CREDITS_AUDIT_RECORD_ONLY);
        assertThat(expiredDecision.getCreditsReversedImmediately()).isEqualByComparingTo("0.00");
        assertThat(expiredDecision.getProjectedAvailableBalance()).isEqualByComparingTo("100.00");

        EvaluateCreditReversalRequest duplicateRevReq = EvaluateCreditReversalRequest.builder()
                .companyId(100L)
                .referralSubmissionId(504L)
                .beneficiaryUserId(100L)
                .currentRewardState(CreditRewardLifecycleState.REVERSED)
                .reversalReason(CreditReversalReasonType.EARLY_EMPLOYMENT_TERMINATION)
                .originalCreditQuantity(new BigDecimal("500.00"))
                .currentAvailableCredits(new BigDecimal("100.00"))
                .duplicateReversalEvent(true)
                .build();

        CreditReversalDecisionDto idempDecision = service.evaluateReversalAndCompensation(duplicateRevReq, companyAdminAuth);
        assertThat(idempDecision.getDisposition()).isEqualTo(CreditReversalDisposition.IDEMPOTENT_ALREADY_REVERSED);
        assertThat(idempDecision.getCreditsReversedImmediately()).isEqualByComparingTo("0.00");
    }

    // =========================================================================
    // 6. Policy Creation & Versioning Tests
    // =========================================================================

    @Test
    @DisplayName("6.1 Creating and versioning a company credit reward policy supersedes prior active version")
    void shouldCreateAndVersionCompanyCreditRewardPolicy() {
        CompanyMember activeMembership = CompanyMember.builder()
                .companyId(100L)
                .userId(10L)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 10L)).thenReturn(Optional.of(activeMembership));
        when(rewardPolicyRepository.findByIdempotencyKey("IDEM-POL-V2")).thenReturn(Optional.empty());

        HirrCreditRewardPolicyEntity v1Active = HirrCreditRewardPolicyEntity.builder()
                .id(1L)
                .companyId(100L)
                .policyCode("STD_ENG_CREDITS")
                .policyVersion(1)
                .status(CreditPolicyStatus.ACTIVE)
                .build();

        when(rewardPolicyRepository.findFirstByCompanyIdAndPolicyCodeOrderByPolicyVersionDesc(100L, "STD_ENG_CREDITS"))
                .thenReturn(Optional.of(v1Active));
        when(rewardPolicyRepository.save(any(HirrCreditRewardPolicyEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditRewardPolicyEntity arg = inv.getArgument(0);
                    if (arg.getId() == null) arg.setId(2L);
                    return arg;
                });

        CreateCreditRewardPolicyRequest req = CreateCreditRewardPolicyRequest.builder()
                .companyId(100L)
                .policyCode("STD_ENG_CREDITS")
                .policyName("Standard Engineering Referral Credits v2")
                .baseCreditQuantity(new BigDecimal("1500.00"))
                .hiringCreditQuantity(new BigDecimal("1500.00"))
                .retentionDays(60)
                .expirationDays(365)
                .activateImmediately(true)
                .idempotencyKey("IDEM-POL-V2")
                .build();

        CreditRewardPolicyDto created = service.createOrVersionRewardPolicy(req, companyAdminAuth);

        assertThat(created.getPolicyVersion()).isEqualTo(2);
        assertThat(created.getStatus()).isEqualTo(CreditPolicyStatus.ACTIVE);
        assertThat(created.getBaseCreditQuantity()).isEqualByComparingTo("1500.00");
        assertThat(v1Active.getStatus()).isEqualTo(CreditPolicyStatus.SUPERSEDED);
        verify(auditLogRepository, times(1)).save(any(HirrCreditDomainAuditLogEntity.class));
    }
}

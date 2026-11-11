package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.service.impl.ReferralDomainValidationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReferralDomainValidationServiceTest {

    private ReferralDomainRulesCatalogue rulesCatalogue;
    private ReferralDomainValidationService validationService;

    @BeforeEach
    void setUp() {
        rulesCatalogue = new ReferralDomainRulesCatalogue();
        validationService = new ReferralDomainValidationServiceImpl(rulesCatalogue);
    }

    @Test
    @DisplayName("Should return domain overview with 8 concepts and 25 business rules")
    void shouldReturnCompleteDomainOverview() {
        ReferralDomainOverviewDto overview = validationService.getDomainOverview();

        assertThat(overview).isNotNull();
        assertThat(overview.getDomainName()).contains("Enterprise Referral & Bounty Escrow Subsystem");
        assertThat(overview.getTotalConcepts()).isEqualTo(8);
        assertThat(overview.getTotalBusinessRules()).isEqualTo(25);
        assertThat(overview.getPolicyBoundaries()).isNotEmpty();
        assertThat(overview.getActiveEnforcedRules()).isGreaterThan(0);
        assertThat(overview.isEligibilityAndRewardStrictlyDecoupled()).isTrue();
        assertThat(overview.isFinancialSettlementDecoupled()).isTrue();
        assertThat(overview.isMultiTenantSchemaIsolationGuaranteed()).isTrue();
    }

    @Test
    @DisplayName("Should return all 8 core domain concepts")
    void shouldReturnAllEightDomainConcepts() {
        List<ReferralDomainConceptDto> concepts = validationService.getDomainConcepts();

        assertThat(concepts).hasSize(8);
        assertThat(concepts).extracting(ReferralDomainConceptDto::getName)
                .contains(
                        "Corporate Referral Program & Bounty Campaign",
                        "Referral Participation & Attribution",
                        "Candidate & Application Reference",
                        "Referral Eligibility vs. Reward Eligibility Separation",
                        "Referral Lifecycle & State Transitions",
                        "Company Configuration vs. Platform Governance",
                        "Reward & Financial Settlement Decoupling",
                        "Administrative Governance & Tamper-Evident Audit"
                );
    }

    @Test
    @DisplayName("Should filter business rules by category and layer")
    void shouldFilterBusinessRulesByCategoryAndLayer() {
        List<ReferralBusinessRuleDto> identityRules = validationService.getBusinessRules(
                ReferralRuleCategory.IDENTITY_AND_OWNERSHIP, null
        );
        assertThat(identityRules).isNotEmpty();
        assertThat(identityRules).allMatch(r -> r.getCategory() == ReferralRuleCategory.IDENTITY_AND_OWNERSHIP);

        List<ReferralBusinessRuleDto> entityRules = validationService.getBusinessRules(
                null, RuleEnforcementLayer.ENTITY_INVARIANT
        );
        assertThat(entityRules).isNotEmpty();
        assertThat(entityRules).allMatch(r -> r.getEnforcementLayer() == RuleEnforcementLayer.ENTITY_INVARIANT);
    }

    @Test
    @DisplayName("Should find business rule by ID")
    void shouldFindBusinessRuleById() {
        ReferralBusinessRuleDto rule = validationService.getBusinessRuleById("REF-DOM-010");
        assertThat(rule).isNotNull();
        assertThat(rule.getRuleId()).isEqualTo("REF-DOM-010");
        assertThat(rule.getRuleName()).contains("Anti-Self-Referral");
        assertThat(rule.getErrorCode()).isEqualTo("ERR_SELF_REFERRAL_DISALLOWED");

        ReferralBusinessRuleDto nonExistent = validationService.getBusinessRuleById("REF-NON-EXISTENT");
        assertThat(nonExistent).isNull();
    }

    @Test
    @DisplayName("Should validate successfully for valid referral candidate")
    void shouldValidateSuccessfullyForValidCandidate() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .candidateEmail("candidate@domain.com")
                .candidatePhone("+1234567890")
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(1500))
                .isExistingActiveCandidate(false)
                .isHired(false)
                .isRetentionPeriodMet(false)
                .hasEarlyResigned(false)
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.ELIGIBLE);
        assertThat(result.getRewardEligibility()).isEqualTo(RewardEligibilityStatus.PENDING_QUALIFICATION);
        assertThat(result.getRuleViolations()).isEmpty();
    }

    @Test
    @DisplayName("REF-DOM-001: Should reject invalid referrer user ID")
    void shouldRejectInvalidReferrerUserId() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(0L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.INELIGIBLE_TERMS_UNMET);
        assertThat(result.getRuleViolations()).anyMatch(v -> v.contains("REF-DOM-001"));
    }

    @Test
    @DisplayName("REF-DOM-002: Should reject tenant context company ID mismatch")
    void shouldRejectTenantContextMismatch() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(200L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getRuleViolations()).anyMatch(v -> v.contains("REF-DOM-002"));
    }

    @Test
    @DisplayName("REF-DOM-010: Should reject self-referral when referrer and candidate user ID match")
    void shouldRejectSelfReferral() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(10L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(1000))
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.INELIGIBLE_SELF_REFERRAL);
        assertThat(result.getRewardEligibility()).isEqualTo(RewardEligibilityStatus.NOT_ELIGIBLE);
        assertThat(result.getRuleViolations()).anyMatch(v -> v.contains("REF-DOM-010"));
    }

    @Test
    @DisplayName("REF-DOM-011: Should reject referral when job is closed or inactive")
    void shouldRejectInactiveJob() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(false)
                .isCampaignActive(true)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(1000))
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.INELIGIBLE_JOB_CLOSED);
        assertThat(result.getRuleViolations()).anyMatch(v -> v.contains("REF-DOM-011"));
    }

    @Test
    @DisplayName("REF-DOM-012: Should reject referral when campaign is expired")
    void shouldRejectExpiredCampaign() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(false)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(1000))
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.INELIGIBLE_EXPIRED_CAMPAIGN);
        assertThat(result.getRuleViolations()).anyMatch(v -> v.contains("REF-DOM-012"));
    }

    @Test
    @DisplayName("REF-DOM-020: Should reject duplicate referral when candidate is already active")
    void shouldRejectDuplicateExistingCandidate() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .isExistingActiveCandidate(true)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(1000))
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.INELIGIBLE_EXISTING_CANDIDATE);
        assertThat(result.getRuleViolations()).anyMatch(v -> v.contains("REF-DOM-020"));
    }

    @Test
    @DisplayName("REF-DOM-053: Should reject invalid ISO-4217 currency or negative bounty")
    void shouldRejectInvalidCurrencyOrNegativeBounty() {
        ReferralDomainValidationRequest invalidCurrencyReq = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .currency("INVALID_CURR")
                .bountyAmount(BigDecimal.valueOf(1000))
                .build();

        ReferralDomainValidationResultDto resultCurrency = validationService.validateReferralDomainPayload(invalidCurrencyReq);
        assertThat(resultCurrency.isValid()).isFalse();
        assertThat(resultCurrency.getRuleViolations()).anyMatch(v -> v.contains("REF-DOM-053"));

        ReferralDomainValidationRequest negativeAmountReq = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(-500))
                .build();

        ReferralDomainValidationResultDto resultAmount = validationService.validateReferralDomainPayload(negativeAmountReq);
        assertThat(resultAmount.isValid()).isFalse();
        assertThat(resultAmount.getRuleViolations()).anyMatch(v -> v.contains("REF-DOM-053"));
    }

    @Test
    @DisplayName("Decoupled Reward: Candidate hired and 90-day retention met qualifies for milestone satisfied")
    void shouldSatisfyMilestoneWhenCandidateHiredAndRetentionMet() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .isHired(true)
                .isRetentionPeriodMet(true)
                .hasEarlyResigned(false)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(2500))
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.ELIGIBLE);
        assertThat(result.getRewardEligibility()).isEqualTo(RewardEligibilityStatus.MILESTONE_SATISFIED);
    }

    @Test
    @DisplayName("Decoupled Reward: Candidate hired but early resignation forfeits reward")
    void shouldForfeitRewardOnEarlyResignation() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .isHired(true)
                .isRetentionPeriodMet(false)
                .hasEarlyResigned(true)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(2500))
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.ELIGIBLE);
        assertThat(result.getRewardEligibility()).isEqualTo(RewardEligibilityStatus.FORFEITED_EARLY_RESIGNATION);
    }

    @Test
    @DisplayName("Decoupled Reward: Candidate hired but retention period in progress qualifies pending milestone")
    void shouldSetPendingMilestoneWhenRetentionInProgress() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .tenantContextCompanyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .isJobActive(true)
                .isCampaignActive(true)
                .isHired(true)
                .isRetentionPeriodMet(false)
                .hasEarlyResigned(false)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(2500))
                .build();

        ReferralDomainValidationResultDto result = validationService.validateReferralDomainPayload(request);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.ELIGIBLE);
        assertThat(result.getRewardEligibility()).isEqualTo(RewardEligibilityStatus.QUALIFIED_PENDING_MILESTONE);
    }
}

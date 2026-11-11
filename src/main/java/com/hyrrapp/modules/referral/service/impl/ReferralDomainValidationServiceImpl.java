package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.service.ReferralDomainRulesCatalogue;
import com.hyrrapp.modules.referral.service.ReferralDomainValidationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralDomainValidationServiceImpl implements ReferralDomainValidationService {

    private final ReferralDomainRulesCatalogue rulesCatalogue;

    @Override
    public ReferralDomainOverviewDto getDomainOverview() {
        List<ReferralDomainConceptDto> concepts = rulesCatalogue.getDomainConcepts();
        List<ReferralBusinessRuleDto> rules = rulesCatalogue.getBusinessRules();
        List<ReferralPolicyBoundaryDto> boundaries = rulesCatalogue.getPolicyBoundaries();

        int activeRules = (int) rules.stream().filter(r -> r.getStatus() == RuleStatus.ACTIVE_ENFORCED).count();
        int plannedRules = (int) rules.stream().filter(r -> r.getStatus() == RuleStatus.PLANNED_FUTURE_MODULE).count();

        Map<String, Integer> rulesByCategory = new LinkedHashMap<>();
        for (ReferralRuleCategory cat : ReferralRuleCategory.values()) {
            int count = (int) rules.stream().filter(r -> r.getCategory() == cat).count();
            rulesByCategory.put(cat.name(), count);
        }

        return ReferralDomainOverviewDto.builder()
                .domainName("HirrApp Enterprise Referral & Bounty Escrow Subsystem")
                .version("Module 02 - Domain Model & Business Rules Definition")
                .timestamp(LocalDateTime.now())
                .totalConcepts(concepts.size())
                .totalBusinessRules(rules.size())
                .activeEnforcedRules(activeRules)
                .plannedRules(plannedRules)
                .rulesByCategory(rulesByCategory)
                .concepts(concepts)
                .policyBoundaries(boundaries)
                .eligibilityAndRewardStrictlyDecoupled(true)
                .financialSettlementDecoupled(true)
                .multiTenantSchemaIsolationGuaranteed(true)
                .readyForNextModule("Module 03 — Referral Database Schema & Versioned Migration Framework")
                .build();
    }

    @Override
    public List<ReferralDomainConceptDto> getDomainConcepts() {
        return rulesCatalogue.getDomainConcepts();
    }

    @Override
    public List<ReferralBusinessRuleDto> getBusinessRules(ReferralRuleCategory category, RuleEnforcementLayer layer) {
        List<ReferralBusinessRuleDto> rules = rulesCatalogue.getBusinessRules();
        return rules.stream()
                .filter(r -> category == null || r.getCategory() == category)
                .filter(r -> layer == null || r.getEnforcementLayer() == layer)
                .collect(Collectors.toList());
    }

    @Override
    public ReferralBusinessRuleDto getBusinessRuleById(String ruleId) {
        return rulesCatalogue.getBusinessRules().stream()
                .filter(r -> r.getRuleId().equalsIgnoreCase(ruleId))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<ReferralPolicyBoundaryDto> getPolicyBoundaries() {
        return rulesCatalogue.getPolicyBoundaries();
    }

    @Override
    public ReferralDomainValidationResultDto validateReferralDomainPayload(ReferralDomainValidationRequest request) {
        List<String> violations = new ArrayList<>();
        List<String> errorCodes = new ArrayList<>();
        int evaluated = 0;

        ReferralEligibilityStatus refEligibility = ReferralEligibilityStatus.ELIGIBLE;
        RewardEligibilityStatus rewEligibility = RewardEligibilityStatus.PENDING_QUALIFICATION;

        // 1. REF-DOM-001: Referrer must be active user
        evaluated++;
        if (request.getReferrerUserId() == null || request.getReferrerUserId() <= 0) {
            violations.add("REF-DOM-001: Referrer user ID must reference a valid registered user.");
            errorCodes.add("ERR_REFERRER_NOT_FOUND");
            refEligibility = ReferralEligibilityStatus.INELIGIBLE_TERMS_UNMET;
        }

        // 2. REF-DOM-002: Tenant isolation check
        evaluated++;
        if (request.getTenantContextCompanyId() != null &&
                !request.getTenantContextCompanyId().equals(request.getCompanyId())) {
            violations.add("REF-DOM-002: Referral tenant context mismatch. Request companyId does not match authenticated tenant context.");
            errorCodes.add("ERR_TENANT_MISMATCH");
            refEligibility = ReferralEligibilityStatus.INELIGIBLE_TERMS_UNMET;
        }

        // 3. REF-DOM-010: Candidate Anti-Self-Referral invariant
        evaluated++;
        if (request.getReferrerUserId() != null && request.getCandidateUserId() != null &&
                request.getReferrerUserId().equals(request.getCandidateUserId())) {
            violations.add("REF-DOM-010: Referrer cannot refer themselves for an open position.");
            errorCodes.add("ERR_SELF_REFERRAL_DISALLOWED");
            refEligibility = ReferralEligibilityStatus.INELIGIBLE_SELF_REFERRAL;
        }

        // 4. REF-DOM-011: Job Active Status check
        evaluated++;
        if (Boolean.FALSE.equals(request.getIsJobActive())) {
            violations.add("REF-DOM-011: Job requisition is not in ACTIVE status. Referrals cannot be submitted for draft or closed jobs.");
            errorCodes.add("ERR_JOB_NOT_ACCEPTING_REFERRALS");
            refEligibility = ReferralEligibilityStatus.INELIGIBLE_JOB_CLOSED;
        }

        // 5. REF-DOM-012: Campaign Active Status check
        evaluated++;
        if (Boolean.FALSE.equals(request.getIsCampaignActive())) {
            violations.add("REF-DOM-012: The parent referral campaign is expired or inactive.");
            errorCodes.add("ERR_CAMPAIGN_INACTIVE_OR_EXPIRED");
            refEligibility = ReferralEligibilityStatus.INELIGIBLE_EXPIRED_CAMPAIGN;
        }

        // 6. REF-DOM-020: Existing Active Candidate Collision
        evaluated++;
        if (Boolean.TRUE.equals(request.getIsExistingActiveCandidate())) {
            violations.add("REF-DOM-020: Candidate already has an active direct application within the cooling-off window. Prior referral attribution is denied.");
            errorCodes.add("ERR_EXISTING_ACTIVE_CANDIDATE");
            refEligibility = ReferralEligibilityStatus.INELIGIBLE_EXISTING_CANDIDATE;
        }

        // 7. REF-DOM-053: Valid Bounty Currency & Amount invariant
        evaluated++;
        if (request.getBountyAmount() != null) {
            if (request.getBountyAmount().compareTo(BigDecimal.ZERO) < 0) {
                violations.add("REF-DOM-053: Bounty amount must be non-negative.");
                errorCodes.add("ERR_INVALID_BOUNTY_CURRENCY");
            }
            if (request.getCurrency() == null || request.getCurrency().trim().length() != 3) {
                violations.add("REF-DOM-053: Currency code must be a valid 3-character ISO-4217 code (e.g. INR, USD).");
                errorCodes.add("ERR_INVALID_BOUNTY_CURRENCY");
            }
        }

        // 8. Decoupled Reward Eligibility Evaluation
        evaluated++;
        if (refEligibility != ReferralEligibilityStatus.ELIGIBLE) {
            rewEligibility = RewardEligibilityStatus.NOT_ELIGIBLE;
        } else {
            if (Boolean.TRUE.equals(request.getHasEarlyResigned())) {
                rewEligibility = RewardEligibilityStatus.FORFEITED_EARLY_RESIGNATION;
            } else if (Boolean.TRUE.equals(request.getIsHired()) && Boolean.TRUE.equals(request.getIsRetentionPeriodMet())) {
                rewEligibility = RewardEligibilityStatus.MILESTONE_SATISFIED;
            } else if (Boolean.TRUE.equals(request.getIsHired())) {
                rewEligibility = RewardEligibilityStatus.QUALIFIED_PENDING_MILESTONE;
            } else {
                rewEligibility = RewardEligibilityStatus.PENDING_QUALIFICATION;
            }
        }

        boolean isValid = violations.isEmpty();

        String advice = isValid
                ? "Domain rules satisfied. Candidate is eligible for pipeline admission under " + refEligibility +
                ". Reward status is " + rewEligibility + " (Financial disbursement strictly deferred to Module 46/50)."
                : "Domain invariants violated. Submission blocked by " + violations.size() + " business rule checks.";

        return ReferralDomainValidationResultDto.builder()
                .valid(isValid)
                .referralEligibility(refEligibility)
                .rewardEligibility(rewEligibility)
                .ruleViolations(violations)
                .errorCodes(errorCodes)
                .evaluatedRulesCount(evaluated)
                .financialSettlementAdvice(advice)
                .build();
    }
}


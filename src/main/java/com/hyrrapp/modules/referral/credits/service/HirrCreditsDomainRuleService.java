package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.model.FeatureRedemptionContractSpec;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface HirrCreditsDomainRuleService {

    HirrCreditsDomainOverviewDto getCreditsDomainOverview();

    List<FeatureRedemptionContractSpec> getFeatureRedemptionContracts();

    CreditRewardPolicyDto createOrVersionRewardPolicy(CreateCreditRewardPolicyRequest request, Authentication authentication);

    CreditRewardPolicyDto activateRewardPolicy(Long policyId, Authentication authentication);

    List<CreditRewardPolicyDto> listCompanyRewardPolicies(Long companyId, Authentication authentication);

    CreditRedemptionPricingPolicyDto createOrVersionPricingPolicy(CreateCreditPricingPolicyRequest request, Authentication authentication);

    CreditRedemptionPricingPolicyDto activatePricingPolicy(Long pricingPolicyId, Authentication authentication);

    List<CreditRedemptionPricingPolicyDto> listActivePricingPolicies();

    CreditRewardEligibilityDecisionDto evaluateRewardEligibility(
            EvaluateCreditRewardEligibilityRequest request,
            Authentication authentication
    );

    CreditTransactionValidationResultDto validateCreditTransaction(
            ValidateCreditTransactionRequest request,
            Authentication authentication
    );

    CreditRedemptionEvaluationDto evaluateRedemptionRules(
            EvaluateCreditRedemptionRequest request,
            Authentication authentication
    );

    CreditReversalDecisionDto evaluateReversalAndCompensation(
            EvaluateCreditReversalRequest request,
            Authentication authentication
    );
}


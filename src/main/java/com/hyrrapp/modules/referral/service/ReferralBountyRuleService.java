package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface ReferralBountyRuleService {

    ReferralBountyRuleDto createRule(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            CreateBountyRuleRequest request);

    List<ReferralBountyRuleDto> getRulesForCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            BountyRuleStatus statusFilter);

    ReferralBountyRuleDto getRuleById(
            Authentication authentication,
            Long companyId,
            Long ruleId);

    ReferralBountyRuleDto updateRule(
            Authentication authentication,
            Long companyId,
            Long ruleId,
            UpdateBountyRuleRequest request);

    ReferralBountyRuleDto activateRule(
            Authentication authentication,
            Long companyId,
            Long ruleId);

    ReferralBountyRuleDto deactivateRule(
            Authentication authentication,
            Long companyId,
            Long ruleId);

    ReferralBountyRuleDto archiveRule(
            Authentication authentication,
            Long companyId,
            Long ruleId);

    List<ReferralBountyRuleVersionDto> getRuleVersions(
            Authentication authentication,
            Long companyId,
            Long ruleId);

    ReferralRewardEvaluationResultDto evaluateReferralReward(
            Authentication authentication,
            Long companyId,
            ReferralRewardEvaluationRequest request);

    List<ReferralRewardEvaluationResultDto> getEvaluationHistory(
            Authentication authentication,
            Long companyId,
            Long referralId);
}


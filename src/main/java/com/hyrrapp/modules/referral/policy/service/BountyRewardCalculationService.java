package com.hyrrapp.modules.referral.policy.service;

import com.hyrrapp.modules.referral.policy.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface BountyRewardCalculationService {

    BountyPolicyDto createPolicy(Long companyId, Long campaignId, CreateBountyPolicyRequest request, Authentication authentication);

    BountyPolicyDto updatePolicy(Long companyId, Long campaignId, Long policyId, UpdateBountyPolicyRequest request, Authentication authentication);

    BountyPolicyDto activatePolicy(Long companyId, Long campaignId, Long policyId, Authentication authentication);

    BountyPolicyDto retirePolicy(Long companyId, Long campaignId, Long policyId, Authentication authentication);

    BountyPolicyDto getPolicy(Long companyId, Long campaignId, Long policyId, Authentication authentication);

    Page<BountyPolicyDto> listPolicies(Long companyId, Long campaignId, Pageable pageable, Authentication authentication);

    List<BountyPolicyVersionDto> getPolicyVersions(Long companyId, Long campaignId, Long policyId, Authentication authentication);

    BountyPolicyVersionDto getPolicyVersion(Long companyId, Long campaignId, Long policyId, Integer versionNumber, Authentication authentication);

    RewardCalculationResultDto previewCalculation(Long companyId, Long campaignId, RewardCalculationPreviewRequest request, Authentication authentication);

    RewardCalculationResultDto evaluateAndRecordReward(Long companyId, Long campaignId, EvaluateRewardRequest request, Authentication authentication);

    Page<RewardCalculationResultDto> getCalculations(Long companyId, Long campaignId, Pageable pageable, Authentication authentication);
}


package com.hyrrapp.modules.referral.distribution.service;

import com.hyrrapp.modules.referral.distribution.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface PlatformCommissionDistributionService {

    CommissionPolicyDto createPolicy(CreateCommissionPolicyRequest request, Authentication authentication);

    CommissionPolicyDto updatePolicy(Long policyId, UpdateCommissionPolicyRequest request, Authentication authentication);

    CommissionPolicyDto activatePolicy(Long policyId, Authentication authentication);

    CommissionPolicyDto retirePolicy(Long policyId, Authentication authentication);

    CommissionPolicyDto getPolicy(Long policyId, Authentication authentication);

    Page<CommissionPolicyDto> listPolicies(Long companyId, Long campaignId, Pageable pageable, Authentication authentication);

    List<CommissionPolicyVersionDto> getPolicyVersions(Long policyId, Authentication authentication);

    CommissionPolicyVersionDto getPolicyVersion(Long policyId, Integer versionNumber, Authentication authentication);

    RewardDistributionResultDto previewDistribution(Long companyId, Long campaignId, DistributionPreviewRequest request, Authentication authentication);

    RewardDistributionResultDto calculateAndRecordDistribution(Long companyId, Long campaignId, CalculateDistributionRequest request, Authentication authentication);

    Page<RewardDistributionResultDto> getDistributions(Long companyId, Long campaignId, Pageable pageable, Authentication authentication);

    RewardDistributionResultDto getDistributionByReference(Long companyId, String distributionReference, Authentication authentication);
}


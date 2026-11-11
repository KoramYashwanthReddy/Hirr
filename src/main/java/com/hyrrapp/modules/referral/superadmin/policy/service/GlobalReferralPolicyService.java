package com.hyrrapp.modules.referral.superadmin.policy.service;

import com.hyrrapp.modules.referral.superadmin.policy.dto.*;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyCategory;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface GlobalReferralPolicyService {

    GlobalPolicyMetricsDto getPolicyMetrics();

    Page<GlobalPolicySummaryDto> searchPolicies(
            GlobalPolicyCategory category,
            GlobalPolicyStatus status,
            String query,
            Pageable pageable
    );

    GlobalPolicyDetailDto getPolicyDetail(String policyKey);

    GlobalPolicyVersionDto getPolicyVersion(String policyKey, Integer versionNumber);

    List<GlobalPolicyVersionDto> getVersionHistory(String policyKey);

    PolicyDiffResultDto compareDraftWithActive(String policyKey);

    GlobalPolicyDetailDto createPolicy(CreateGlobalPolicyRequest request, Authentication authentication);

    GlobalPolicyVersionDto updatePolicyDraft(String policyKey, UpdatePolicyDraftRequest request, Authentication authentication);

    PolicyValidationResultDto validatePolicyDraft(String policyKey);

    GlobalPolicyVersionDto publishPolicy(String policyKey, PublishPolicyRequest request, Authentication authentication);

    GlobalPolicyVersionDto retirePolicy(String policyKey, String changeRationale, Authentication authentication);

    // Authoritative runtime lookup
    Optional<GlobalPolicyVersionDto> resolveEffectivePolicy(String policyKey, LocalDateTime asOf);
}


package com.hyrrapp.modules.referral.completeness.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.*;

import java.util.List;

public interface ReferralResumeCompletenessPolicyService {

    CompletenessPolicyDto createPolicy(CreateCompletenessPolicyRequest request, UserPrincipal principal);

    CompletenessPolicyDto updatePolicy(Long policyId, UpdateCompletenessPolicyRequest request, UserPrincipal principal);

    CompletenessPolicyDto getPolicyById(Long policyId, UserPrincipal principal);

    CompletenessPolicyDto getPolicyByCode(String policyCode, UserPrincipal principal);

    List<CompletenessPolicyDto> getPoliciesForCompany(Long companyId, UserPrincipal principal);

    List<CompletenessPolicyVersionDto> getPolicyVersions(Long policyId, UserPrincipal principal);

    CompletenessPolicyDto resolveEffectivePolicy(Long companyId, Long jobId, Long campaignId);
}


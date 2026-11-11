package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.PolicyVersionStatus;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Authoritative service contract for HirrApp Module 18:
 * Referral Campaign Approval, Eligibility Policies & Policy Versioning.
 */
public interface ReferralEligibilityPolicyService {

    // 1. POLICY VERSION MANAGEMENT
    ReferralPolicyVersionDto createPolicyVersion(
            Authentication authentication, Long companyId, CreatePolicyVersionRequest request);

    ReferralPolicyVersionDto updateDraftPolicyVersion(
            Authentication authentication, Long companyId, Long policyId, UpdatePolicyVersionRequest request);

    ReferralPolicyVersionDto publishPolicyVersion(
            Authentication authentication, Long companyId, Long policyId);

    ReferralPolicyVersionDto retirePolicyVersion(
            Authentication authentication, Long companyId, Long policyId);

    ReferralPolicyVersionDto getPolicyVersion(
            Authentication authentication, Long companyId, Long policyId);

    List<ReferralPolicyVersionDto> listPolicyVersions(
            Authentication authentication, Long companyId, PolicyVersionStatus status);

    ReferralPolicyVersionDto getActivePublishedPolicy(
            Authentication authentication, Long companyId, String policyCode);

    // 2. CAMPAIGN APPROVAL WORKFLOW
    CampaignApprovalDto submitCampaignForApproval(
            Authentication authentication, Long companyId, Long campaignId, SubmitCampaignForApprovalRequest request);

    CampaignApprovalDto approveCampaign(
            Authentication authentication, Long companyId, Long campaignId, ApproveCampaignRequest request);

    CampaignApprovalDto rejectCampaign(
            Authentication authentication, Long companyId, Long campaignId, RejectCampaignRequest request);

    List<CampaignApprovalDto> getCampaignApprovalHistory(
            Authentication authentication, Long companyId, Long campaignId);

    // 3. POLICY EVALUATION ENGINE
    PolicyEvaluationResultDto evaluateCampaignEligibility(
            Authentication authentication, Long companyId, Long campaignId);

    PolicyEvaluationResultDto evaluateReferralSubmissionEligibility(
            Authentication authentication, Long companyId, Long campaignId, String candidateEmail, Long referrerUserId);

    // 4. POLICY REVALIDATION IMPACT
    PolicyRevalidationImpactDto analyzePolicyImpact(
            Authentication authentication, Long companyId, Long policyVersionId);
}


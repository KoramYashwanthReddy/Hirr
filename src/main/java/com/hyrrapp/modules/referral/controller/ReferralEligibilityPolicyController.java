package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.PolicyVersionStatus;
import com.hyrrapp.modules.referral.service.ReferralEligibilityPolicyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Module 18:
 * Referral Campaign Approval, Eligibility Policies & Policy Versioning.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ReferralEligibilityPolicyController {

    private final ReferralEligibilityPolicyService policyService;

    // =========================================================================
    // 1. CAMPAIGN APPROVAL ENDPOINTS
    // =========================================================================

    @PostMapping({"/api/v1/referrals/campaigns/{campaignId}/submit-approval", "/api/referrals/campaigns/{campaignId}/submit-approval"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CampaignApprovalDto>> submitCampaignForApproval(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @RequestBody(required = false) SubmitCampaignForApprovalRequest request,
            Authentication authentication) {

        log.info("REST: Submitting campaign #{} for approval (company: {})", campaignId, companyId);
        CampaignApprovalDto result = policyService.submitCampaignForApproval(
                authentication, companyId, campaignId, request);

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.success("Campaign submitted for approval successfully", result));
    }

    @PostMapping({"/api/v1/referrals/campaigns/{campaignId}/approve", "/api/referrals/campaigns/{campaignId}/approve"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CampaignApprovalDto>> approveCampaign(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @RequestBody(required = false) ApproveCampaignRequest request,
            Authentication authentication) {

        log.info("REST: Approving campaign #{} (company: {})", campaignId, companyId);
        CampaignApprovalDto result = policyService.approveCampaign(
                authentication, companyId, campaignId, request);

        return ResponseEntity.ok(ApiResponse.success("Campaign approved successfully", result));
    }

    @PostMapping({"/api/v1/referrals/campaigns/{campaignId}/reject", "/api/referrals/campaigns/{campaignId}/reject"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CampaignApprovalDto>> rejectCampaign(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody RejectCampaignRequest request,
            Authentication authentication) {

        log.info("REST: Rejecting campaign #{} (reason: {})", campaignId, request.getRejectionReasonCode());
        CampaignApprovalDto result = policyService.rejectCampaign(
                authentication, companyId, campaignId, request);

        return ResponseEntity.ok(ApiResponse.success("Campaign rejected", result));
    }

    @GetMapping({"/api/v1/referrals/campaigns/{campaignId}/approval-history", "/api/referrals/campaigns/{campaignId}/approval-history"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CampaignApprovalDto>>> getCampaignApprovalHistory(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Fetching approval history for campaign #{}", campaignId);
        List<CampaignApprovalDto> history = policyService.getCampaignApprovalHistory(
                authentication, companyId, campaignId);

        return ResponseEntity.ok(ApiResponse.success("Campaign approval history retrieved successfully", history));
    }

    @GetMapping({"/api/v1/referrals/campaigns/{campaignId}/evaluate-policy", "/api/referrals/campaigns/{campaignId}/evaluate-policy"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PolicyEvaluationResultDto>> evaluateCampaignPolicy(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Evaluating policy eligibility for campaign #{}", campaignId);
        PolicyEvaluationResultDto result = policyService.evaluateCampaignEligibility(
                authentication, companyId, campaignId);

        return ResponseEntity.ok(ApiResponse.success("Policy evaluation completed", result));
    }

    // =========================================================================
    // 2. POLICY VERSION MANAGEMENT ENDPOINTS
    // =========================================================================

    @PostMapping({"/api/v1/referrals/policies", "/api/referrals/policies"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralPolicyVersionDto>> createPolicyVersion(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CreatePolicyVersionRequest request,
            Authentication authentication) {

        log.info("REST: Creating referral policy version code: {}", request.getPolicyCode());
        ReferralPolicyVersionDto created = policyService.createPolicyVersion(
                authentication, companyId, request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Referral policy version draft created successfully", created));
    }

    @PutMapping({"/api/v1/referrals/policies/{policyId}", "/api/referrals/policies/{policyId}"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralPolicyVersionDto>> updateDraftPolicyVersion(
            @PathVariable Long policyId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody UpdatePolicyVersionRequest request,
            Authentication authentication) {

        log.info("REST: Updating referral policy draft #{}", policyId);
        ReferralPolicyVersionDto updated = policyService.updateDraftPolicyVersion(
                authentication, companyId, policyId, request);

        return ResponseEntity.ok(ApiResponse.success("Policy draft updated successfully", updated));
    }

    @PostMapping({"/api/v1/referrals/policies/{policyId}/publish", "/api/referrals/policies/{policyId}/publish"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralPolicyVersionDto>> publishPolicyVersion(
            @PathVariable Long policyId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Publishing referral policy version #{}", policyId);
        ReferralPolicyVersionDto published = policyService.publishPolicyVersion(
                authentication, companyId, policyId);

        return ResponseEntity.ok(ApiResponse.success("Referral policy version published successfully", published));
    }

    @PostMapping({"/api/v1/referrals/policies/{policyId}/retire", "/api/referrals/policies/{policyId}/retire"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralPolicyVersionDto>> retirePolicyVersion(
            @PathVariable Long policyId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Retiring referral policy version #{}", policyId);
        ReferralPolicyVersionDto retired = policyService.retirePolicyVersion(
                authentication, companyId, policyId);

        return ResponseEntity.ok(ApiResponse.success("Referral policy version retired successfully", retired));
    }

    @GetMapping({"/api/v1/referrals/policies/{policyId}", "/api/referrals/policies/{policyId}"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralPolicyVersionDto>> getPolicyVersion(
            @PathVariable Long policyId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Retrieving referral policy version #{}", policyId);
        ReferralPolicyVersionDto policy = policyService.getPolicyVersion(
                authentication, companyId, policyId);

        return ResponseEntity.ok(ApiResponse.success("Policy version retrieved successfully", policy));
    }

    @GetMapping({"/api/v1/referrals/policies", "/api/referrals/policies"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralPolicyVersionDto>>> listPolicyVersions(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) PolicyVersionStatus status,
            Authentication authentication) {

        log.info("REST: Listing referral policy versions (company: {}, status: {})", companyId, status);
        List<ReferralPolicyVersionDto> list = policyService.listPolicyVersions(
                authentication, companyId, status);

        return ResponseEntity.ok(ApiResponse.success("Policy versions retrieved successfully", list));
    }

    @GetMapping({"/api/v1/referrals/policies/active", "/api/referrals/policies/active"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralPolicyVersionDto>> getActivePublishedPolicy(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String policyCode,
            Authentication authentication) {

        log.info("REST: Fetching active published policy (company: {}, code: {})", companyId, policyCode);
        ReferralPolicyVersionDto policy = policyService.getActivePublishedPolicy(
                authentication, companyId, policyCode);

        return ResponseEntity.ok(ApiResponse.success("Active published policy retrieved successfully", policy));
    }

    @GetMapping({"/api/v1/referrals/policies/{policyId}/impact", "/api/referrals/policies/{policyId}/impact"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PolicyRevalidationImpactDto>> analyzePolicyImpact(
            @PathVariable Long policyId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Analyzing impact of policy version #{}", policyId);
        PolicyRevalidationImpactDto impact = policyService.analyzePolicyImpact(
                authentication, companyId, policyId);

        return ResponseEntity.ok(ApiResponse.success("Policy impact analysis completed", impact));
    }
}


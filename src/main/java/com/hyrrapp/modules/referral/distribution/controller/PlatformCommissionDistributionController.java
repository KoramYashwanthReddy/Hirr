package com.hyrrapp.modules.referral.distribution.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.distribution.dto.*;
import com.hyrrapp.modules.referral.distribution.service.PlatformCommissionDistributionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/referral")
@RequiredArgsConstructor
public class PlatformCommissionDistributionController {

    private final PlatformCommissionDistributionService distributionService;

    @PostMapping("/commission-policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CommissionPolicyDto>> createPolicy(
            @Valid @RequestBody CreateCommissionPolicyRequest request,
            Authentication authentication) {

        CommissionPolicyDto created = distributionService.createPolicy(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Commission policy created successfully", created));
    }

    @GetMapping("/commission-policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Page<CommissionPolicyDto>>> listPolicies(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long campaignId,
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<CommissionPolicyDto> page = distributionService.listPolicies(companyId, campaignId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Commission policies retrieved successfully", page));
    }

    @GetMapping("/commission-policies/{policyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CommissionPolicyDto>> getPolicy(
            @PathVariable Long policyId,
            Authentication authentication) {

        CommissionPolicyDto policy = distributionService.getPolicy(policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Commission policy retrieved successfully", policy));
    }

    @PutMapping("/commission-policies/{policyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CommissionPolicyDto>> updatePolicy(
            @PathVariable Long policyId,
            @Valid @RequestBody UpdateCommissionPolicyRequest request,
            Authentication authentication) {

        CommissionPolicyDto updated = distributionService.updatePolicy(policyId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Commission policy updated successfully", updated));
    }

    @PostMapping("/commission-policies/{policyId}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CommissionPolicyDto>> activatePolicy(
            @PathVariable Long policyId,
            Authentication authentication) {

        CommissionPolicyDto activated = distributionService.activatePolicy(policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Commission policy activated successfully", activated));
    }

    @PostMapping("/commission-policies/{policyId}/retire")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CommissionPolicyDto>> retirePolicy(
            @PathVariable Long policyId,
            Authentication authentication) {

        CommissionPolicyDto retired = distributionService.retirePolicy(policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Commission policy retired successfully", retired));
    }

    @GetMapping("/commission-policies/{policyId}/versions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<CommissionPolicyVersionDto>>> getPolicyVersions(
            @PathVariable Long policyId,
            Authentication authentication) {

        List<CommissionPolicyVersionDto> versions = distributionService.getPolicyVersions(policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Policy versions retrieved successfully", versions));
    }

    @GetMapping("/commission-policies/{policyId}/versions/{versionNumber}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CommissionPolicyVersionDto>> getPolicyVersion(
            @PathVariable Long policyId,
            @PathVariable Integer versionNumber,
            Authentication authentication) {

        CommissionPolicyVersionDto version = distributionService.getPolicyVersion(policyId, versionNumber, authentication);
        return ResponseEntity.ok(ApiResponse.success("Policy version retrieved successfully", version));
    }

    /* --------------------------------------------------------------------------
       COMPANY / CAMPAIGN REWARD DISTRIBUTION ENDPOINTS
       -------------------------------------------------------------------------- */
    @PostMapping("/companies/{companyId}/referral-campaigns/{campaignId}/reward-distributions/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<RewardDistributionResultDto>> previewDistribution(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody DistributionPreviewRequest request,
            Authentication authentication) {

        RewardDistributionResultDto preview = distributionService.previewDistribution(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reward distribution preview calculated successfully", preview));
    }

    @PostMapping("/companies/{companyId}/referral-campaigns/{campaignId}/reward-distributions/calculate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RewardDistributionResultDto>> calculateDistribution(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody CalculateDistributionRequest request,
            Authentication authentication) {

        RewardDistributionResultDto result = distributionService.calculateAndRecordDistribution(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reward distribution calculated and recorded successfully", result));
    }

    @GetMapping("/companies/{companyId}/referral-campaigns/{campaignId}/reward-distributions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Page<RewardDistributionResultDto>>> getDistributions(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PageableDefault(sort = "calculatedAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<RewardDistributionResultDto> distributions = distributionService.getDistributions(companyId, campaignId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reward distributions retrieved successfully", distributions));
    }

    @GetMapping("/companies/{companyId}/reward-distributions/{distributionReference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<RewardDistributionResultDto>> getDistributionByReference(
            @PathVariable Long companyId,
            @PathVariable String distributionReference,
            Authentication authentication) {

        RewardDistributionResultDto result = distributionService.getDistributionByReference(companyId, distributionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reward distribution retrieved successfully", result));
    }
}


package com.hyrrapp.modules.referral.policy.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.policy.dto.*;
import com.hyrrapp.modules.referral.policy.service.BountyRewardCalculationService;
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
@RequestMapping("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}/bounty-policies")
@RequiredArgsConstructor
public class BountyPolicyCalculationController {

    private final BountyRewardCalculationService calculationService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<BountyPolicyDto>> createPolicy(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody CreateBountyPolicyRequest request,
            Authentication authentication) {

        BountyPolicyDto created = calculationService.createPolicy(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty policy created successfully", created));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Page<BountyPolicyDto>>> listPolicies(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<BountyPolicyDto> page = calculationService.listPolicies(companyId, campaignId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty policies retrieved successfully", page));
    }

    @GetMapping("/{policyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<BountyPolicyDto>> getPolicy(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PathVariable Long policyId,
            Authentication authentication) {

        BountyPolicyDto policy = calculationService.getPolicy(companyId, campaignId, policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty policy retrieved successfully", policy));
    }

    @PutMapping("/{policyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<BountyPolicyDto>> updatePolicy(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PathVariable Long policyId,
            @Valid @RequestBody UpdateBountyPolicyRequest request,
            Authentication authentication) {

        BountyPolicyDto updated = calculationService.updatePolicy(companyId, campaignId, policyId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty policy updated successfully", updated));
    }

    @PostMapping("/{policyId}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<BountyPolicyDto>> activatePolicy(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PathVariable Long policyId,
            Authentication authentication) {

        BountyPolicyDto activated = calculationService.activatePolicy(companyId, campaignId, policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty policy activated successfully", activated));
    }

    @PostMapping("/{policyId}/retire")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<BountyPolicyDto>> retirePolicy(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PathVariable Long policyId,
            Authentication authentication) {

        BountyPolicyDto retired = calculationService.retirePolicy(companyId, campaignId, policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Bounty policy retired successfully", retired));
    }

    @GetMapping("/{policyId}/versions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<BountyPolicyVersionDto>>> getPolicyVersions(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PathVariable Long policyId,
            Authentication authentication) {

        List<BountyPolicyVersionDto> versions = calculationService.getPolicyVersions(companyId, campaignId, policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Policy versions retrieved successfully", versions));
    }

    @GetMapping("/{policyId}/versions/{versionNumber}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<BountyPolicyVersionDto>> getPolicyVersion(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PathVariable Long policyId,
            @PathVariable Integer versionNumber,
            Authentication authentication) {

        BountyPolicyVersionDto version = calculationService.getPolicyVersion(companyId, campaignId, policyId, versionNumber, authentication);
        return ResponseEntity.ok(ApiResponse.success("Policy version retrieved successfully", version));
    }

    @PostMapping("/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<RewardCalculationResultDto>> previewCalculation(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody RewardCalculationPreviewRequest request,
            Authentication authentication) {

        RewardCalculationResultDto preview = calculationService.previewCalculation(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reward calculation preview evaluated successfully", preview));
    }

    @PostMapping("/evaluate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RewardCalculationResultDto>> evaluateReward(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody EvaluateRewardRequest request,
            Authentication authentication) {

        RewardCalculationResultDto result = calculationService.evaluateAndRecordReward(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reward calculated and recorded successfully", result));
    }

    @GetMapping("/calculations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Page<RewardCalculationResultDto>>> getCalculations(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PageableDefault(sort = "calculatedAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<RewardCalculationResultDto> calculations = calculationService.getCalculations(companyId, campaignId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reward calculations retrieved successfully", calculations));
    }
}


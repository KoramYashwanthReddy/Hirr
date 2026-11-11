package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.*;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessPolicyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral-resume-completeness-policies")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
public class ReferralResumeCompletenessPolicyController {

    private final ReferralResumeCompletenessPolicyService policyService;

    /**
     * Creates a new referral resume completeness policy.
     */
    @PostMapping
    public ResponseEntity<ApiResponse<CompletenessPolicyDto>> createPolicy(
            @Valid @RequestBody CreateCompletenessPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Creating completeness policy: code={}, scope={}", request.getPolicyCode(), request.getScope());
        CompletenessPolicyDto created = policyService.createPolicy(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Completeness policy created successfully", created));
    }

    /**
     * Updates an existing policy and bumps its version number snapshot.
     */
    @PutMapping("/{policyId}")
    public ResponseEntity<ApiResponse<CompletenessPolicyDto>> updatePolicy(
            @PathVariable Long policyId,
            @Valid @RequestBody UpdateCompletenessPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Updating completeness policy ID {}", policyId);
        CompletenessPolicyDto updated = policyService.updatePolicy(policyId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Completeness policy updated successfully", updated));
    }

    /**
     * Retrieves policy details by its database ID.
     */
    @GetMapping("/{policyId}")
    public ResponseEntity<ApiResponse<CompletenessPolicyDto>> getPolicyById(
            @PathVariable Long policyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompletenessPolicyDto policy = policyService.getPolicyById(policyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Completeness policy retrieved successfully", policy));
    }

    /**
     * Retrieves policy details by its unique code.
     */
    @GetMapping("/code/{policyCode}")
    public ResponseEntity<ApiResponse<CompletenessPolicyDto>> getPolicyByCode(
            @PathVariable String policyCode,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompletenessPolicyDto policy = policyService.getPolicyByCode(policyCode, principal);
        return ResponseEntity.ok(ApiResponse.success("Completeness policy retrieved successfully", policy));
    }

    /**
     * Retrieves all completeness policies for a given company.
     */
    @GetMapping("/company/{companyId}")
    public ResponseEntity<ApiResponse<List<CompletenessPolicyDto>>> getPoliciesForCompany(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<CompletenessPolicyDto> policies = policyService.getPoliciesForCompany(companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Company completeness policies retrieved successfully", policies));
    }

    /**
     * Retrieves immutable version history for a policy.
     */
    @GetMapping("/{policyId}/versions")
    public ResponseEntity<ApiResponse<List<CompletenessPolicyVersionDto>>> getPolicyVersions(
            @PathVariable Long policyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<CompletenessPolicyVersionDto> versions = policyService.getPolicyVersions(policyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Policy versions retrieved successfully", versions));
    }

    /**
     * Resolves the effective completeness policy given company, job, and campaign context.
     */
    @GetMapping("/effective")
    public ResponseEntity<ApiResponse<CompletenessPolicyDto>> resolveEffectivePolicy(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) Long campaignId) {
        CompletenessPolicyDto effective = policyService.resolveEffectivePolicy(companyId, jobId, campaignId);
        return ResponseEntity.ok(ApiResponse.success("Effective completeness policy resolved successfully", effective));
    }
}


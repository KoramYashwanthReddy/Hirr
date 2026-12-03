package com.hyrrapp.modules.referral.superadmin.policy.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.superadmin.policy.dto.*;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyCategory;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import com.hyrrapp.modules.referral.superadmin.policy.service.GlobalReferralPolicyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Super Admin Global Referral Policy & Credit Reward Configuration Controller (Module 84).
 * Enforces centralized governance, immutable versioning, effective date semantics,
 * and Hirr Credits reward rule management.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/referrals/policies", "/api/superadmin/referrals/policies"})
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_POLICY_MANAGE')")
public class SuperAdminReferralPolicyController {

    private final GlobalReferralPolicyService policyService;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<GlobalPolicyMetricsDto>> getPolicyMetrics() {
        log.debug("SuperAdmin get policy metrics requested");
        GlobalPolicyMetricsDto metrics = policyService.getPolicyMetrics();
        return ResponseEntity.ok(ApiResponse.success("Policy metrics retrieved successfully", metrics));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<GlobalPolicySummaryDto>>> searchPolicies(
            @RequestParam(required = false) GlobalPolicyCategory category,
            @RequestParam(required = false) GlobalPolicyStatus status,
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "q", required = false) String q,
            @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        String effectiveQuery = (query != null && !query.isBlank()) ? query : q;
        log.debug("SuperAdmin search policies: category={}, status={}, query={}", category, status, effectiveQuery);
        Page<GlobalPolicySummaryDto> page = policyService.searchPolicies(category, status, effectiveQuery, pageable);
        return ResponseEntity.ok(ApiResponse.success("Global referral policies retrieved successfully", page));
    }

    @GetMapping("/{policyKey}")
    public ResponseEntity<ApiResponse<GlobalPolicyDetailDto>> getPolicyDetail(
            @PathVariable String policyKey) {
        log.debug("SuperAdmin get policy detail: key={}", policyKey);
        GlobalPolicyDetailDto detail = policyService.getPolicyDetail(policyKey);
        return ResponseEntity.ok(ApiResponse.success("Policy detail retrieved successfully", detail));
    }

    @GetMapping("/{policyKey}/versions")
    public ResponseEntity<ApiResponse<List<GlobalPolicyVersionDto>>> getVersionHistory(
            @PathVariable String policyKey) {
        log.debug("SuperAdmin get policy version history: key={}", policyKey);
        List<GlobalPolicyVersionDto> versions = policyService.getVersionHistory(policyKey);
        return ResponseEntity.ok(ApiResponse.success("Version history retrieved successfully", versions));
    }

    @GetMapping("/{policyKey}/versions/{versionNumber}")
    public ResponseEntity<ApiResponse<GlobalPolicyVersionDto>> getPolicyVersion(
            @PathVariable String policyKey,
            @PathVariable Integer versionNumber) {
        log.debug("SuperAdmin get specific policy version: key={} v{}", policyKey, versionNumber);
        GlobalPolicyVersionDto version = policyService.getPolicyVersion(policyKey, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Policy version retrieved successfully", version));
    }

    @GetMapping("/{policyKey}/diff")
    public ResponseEntity<ApiResponse<PolicyDiffResultDto>> compareDraftWithActive(
            @PathVariable String policyKey) {
        log.debug("SuperAdmin compare draft with active policy: key={}", policyKey);
        PolicyDiffResultDto diff = policyService.compareDraftWithActive(policyKey);
        return ResponseEntity.ok(ApiResponse.success("Draft differences calculated successfully", diff));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<GlobalPolicyDetailDto>> createPolicy(
            @Valid @RequestBody CreateGlobalPolicyRequest request,
            Authentication authentication) {
        log.info("SuperAdmin create global referral policy: key={} name={}", request.getPolicyKey(), request.getName());
        GlobalPolicyDetailDto created = policyService.createPolicy(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Global referral policy created successfully", created));
    }

    @PutMapping("/{policyKey}/draft")
    public ResponseEntity<ApiResponse<GlobalPolicyVersionDto>> updatePolicyDraft(
            @PathVariable String policyKey,
            @Valid @RequestBody UpdatePolicyDraftRequest request,
            Authentication authentication) {
        log.info("SuperAdmin update policy draft: key={}", policyKey);
        GlobalPolicyVersionDto updated = policyService.updatePolicyDraft(policyKey, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Policy draft updated successfully", updated));
    }

    @PostMapping("/{policyKey}/validate")
    public ResponseEntity<ApiResponse<PolicyValidationResultDto>> validatePolicyDraft(
            @PathVariable String policyKey) {
        log.debug("SuperAdmin validate policy draft: key={}", policyKey);
        PolicyValidationResultDto result = policyService.validatePolicyDraft(policyKey);
        return ResponseEntity.ok(ApiResponse.success("Policy draft validated successfully", result));
    }

    @PostMapping("/{policyKey}/publish")
    public ResponseEntity<ApiResponse<GlobalPolicyVersionDto>> publishPolicy(
            @PathVariable String policyKey,
            @Valid @RequestBody PublishPolicyRequest request,
            Authentication authentication) {
        log.info("SuperAdmin publish policy: key={}", policyKey);
        GlobalPolicyVersionDto published = policyService.publishPolicy(policyKey, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Policy published successfully", published));
    }

    @PostMapping("/{policyKey}/retire")
    public ResponseEntity<ApiResponse<GlobalPolicyVersionDto>> retirePolicy(
            @PathVariable String policyKey,
            @RequestParam String reason,
            Authentication authentication) {
        log.info("SuperAdmin retire policy: key={} reason={}", policyKey, reason);
        GlobalPolicyVersionDto retired = policyService.retirePolicy(policyKey, reason, authentication);
        return ResponseEntity.ok(ApiResponse.success("Policy retired successfully", retired));
    }
}


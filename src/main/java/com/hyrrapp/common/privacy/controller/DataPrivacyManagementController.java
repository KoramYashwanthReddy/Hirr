package com.hyrrapp.common.privacy.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.privacy.dto.*;
import com.hyrrapp.common.privacy.service.DataPrivacyManagementService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/privacy")
@RequiredArgsConstructor
public class DataPrivacyManagementController {

    private final DataPrivacyManagementService privacyService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewPrivacyDashboard()")
    public ResponseEntity<ApiResponse<PrivacyCatalogDto>> getCatalog() {
        PrivacyCatalogDto catalog = privacyService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Data privacy catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewPrivacyDashboard()")
    public ResponseEntity<ApiResponse<PrivacySummaryDto>> getSummary() {
        PrivacySummaryDto summary = privacyService.getSummary();
        return ResponseEntity.ok(ApiResponse.success("Data privacy summary metrics retrieved successfully", summary));
    }

    @GetMapping("/categories")
    @PreAuthorize("@supportSecurityEvaluator.canViewPrivacyDashboard()")
    public ResponseEntity<ApiResponse<List<PrivacyDataCategoryDto>>> getDataCategories() {
        List<PrivacyDataCategoryDto> categories = privacyService.getDataCategories();
        return ResponseEntity.ok(ApiResponse.success("Data categories retrieved successfully", categories));
    }

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewPrivacyDashboard()")
    public ResponseEntity<ApiResponse<List<DataRetentionPolicyDto>>> getRetentionPolicies() {
        List<DataRetentionPolicyDto> policies = privacyService.getRetentionPolicies();
        return ResponseEntity.ok(ApiResponse.success("Data retention policies retrieved successfully", policies));
    }

    @PostMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canManagePrivacyPolicies()")
    public ResponseEntity<ApiResponse<DataRetentionPolicyDto>> createRetentionPolicy(
            @Valid @RequestBody CreateRetentionPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal actor,
            HttpServletRequest httpServletRequest) {
        String ip = httpServletRequest != null ? httpServletRequest.getRemoteAddr() : "127.0.0.1";
        DataRetentionPolicyDto created = privacyService.createRetentionPolicy(request, actor, ip);
        return ResponseEntity.ok(ApiResponse.success("Data retention policy created successfully", created));
    }

    @GetMapping("/requests")
    @PreAuthorize("@supportSecurityEvaluator.canViewPrivacyDashboard()")
    public ResponseEntity<ApiResponse<List<PrivacyRequestDto>>> getPrivacyRequests(
            @RequestParam(required = false) String requestType,
            @RequestParam(required = false) String status) {
        List<PrivacyRequestDto> requests = privacyService.getPrivacyRequests(requestType, status);
        return ResponseEntity.ok(ApiResponse.success("Privacy requests retrieved successfully", requests));
    }

    @PostMapping("/requests")
    @PreAuthorize("@supportSecurityEvaluator.canProcessPrivacyRequests()")
    public ResponseEntity<ApiResponse<PrivacyRequestDto>> submitPrivacyRequest(
            @Valid @RequestBody SubmitPrivacyRequestDto dto,
            @AuthenticationPrincipal UserPrincipal actor,
            HttpServletRequest httpServletRequest) {
        String ip = httpServletRequest != null ? httpServletRequest.getRemoteAddr() : "127.0.0.1";
        PrivacyRequestDto submitted = privacyService.submitPrivacyRequest(dto, actor, ip);
        return ResponseEntity.ok(ApiResponse.success("Privacy request submitted successfully", submitted));
    }

    @GetMapping("/deletion-plans")
    @PreAuthorize("@supportSecurityEvaluator.canViewPrivacyDashboard()")
    public ResponseEntity<ApiResponse<List<PrivacyDeletionPlanDto>>> getDeletionPlans() {
        List<PrivacyDeletionPlanDto> plans = privacyService.getDeletionPlans();
        return ResponseEntity.ok(ApiResponse.success("Deletion plans retrieved successfully", plans));
    }

    @PostMapping("/deletion-preview")
    @PreAuthorize("@supportSecurityEvaluator.canProcessPrivacyRequests()")
    public ResponseEntity<ApiResponse<PrivacyDeletionPlanDto>> generateDeletionPreview(
            @RequestBody Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal actor,
            HttpServletRequest httpServletRequest) {
        String targetSubjectIdentifier = payload != null ? payload.get("targetSubjectIdentifier") : null;
        String actionType = payload != null ? payload.get("actionType") : "HARD_DELETE";
        String ip = httpServletRequest != null ? httpServletRequest.getRemoteAddr() : "127.0.0.1";

        PrivacyDeletionPlanDto plan = privacyService.generateDeletionPreview(targetSubjectIdentifier, actionType, actor, ip);
        return ResponseEntity.ok(ApiResponse.success("Deletion preview generated successfully", plan));
    }

    @PostMapping("/deletion-execute/{planId}")
    @PreAuthorize("@supportSecurityEvaluator.canProcessPrivacyRequests()")
    public ResponseEntity<ApiResponse<PrivacyDeletionPlanDto>> executeDeletionOrAnonymization(
            @PathVariable String planId,
            @AuthenticationPrincipal UserPrincipal actor,
            HttpServletRequest httpServletRequest) {
        String ip = httpServletRequest != null ? httpServletRequest.getRemoteAddr() : "127.0.0.1";
        PrivacyDeletionPlanDto plan = privacyService.executeDeletionOrAnonymization(planId, actor, ip);
        return ResponseEntity.ok(ApiResponse.success("Deletion/Anonymization plan executed successfully", plan));
    }

    @GetMapping("/holds")
    @PreAuthorize("@supportSecurityEvaluator.canViewPrivacyDashboard()")
    public ResponseEntity<ApiResponse<List<PrivacyRetentionHoldDto>>> getRetentionHolds(
            @RequestParam(required = false) String status) {
        List<PrivacyRetentionHoldDto> holds = privacyService.getRetentionHolds(status);
        return ResponseEntity.ok(ApiResponse.success("Retention holds retrieved successfully", holds));
    }

    @PostMapping("/holds")
    @PreAuthorize("@supportSecurityEvaluator.canManageRetentionHolds()")
    public ResponseEntity<ApiResponse<PrivacyRetentionHoldDto>> createRetentionHold(
            @Valid @RequestBody CreateRetentionHoldRequest request,
            @AuthenticationPrincipal UserPrincipal actor,
            HttpServletRequest httpServletRequest) {
        String ip = httpServletRequest != null ? httpServletRequest.getRemoteAddr() : "127.0.0.1";
        PrivacyRetentionHoldDto hold = privacyService.createRetentionHold(request, actor, ip);
        return ResponseEntity.ok(ApiResponse.success("Retention hold created successfully", hold));
    }

    @PostMapping("/holds/{holdId}/release")
    @PreAuthorize("@supportSecurityEvaluator.canManageRetentionHolds()")
    public ResponseEntity<ApiResponse<PrivacyRetentionHoldDto>> releaseRetentionHold(
            @PathVariable String holdId,
            @RequestBody(required = false) ReleaseRetentionHoldRequest request,
            @AuthenticationPrincipal UserPrincipal actor,
            HttpServletRequest httpServletRequest) {
        String releaseNotes = request != null ? request.getReleaseNotes() : "Released by operator";
        String ip = httpServletRequest != null ? httpServletRequest.getRemoteAddr() : "127.0.0.1";
        PrivacyRetentionHoldDto hold = privacyService.releaseRetentionHold(holdId, releaseNotes, actor, ip);
        return ResponseEntity.ok(ApiResponse.success("Retention hold released successfully", hold));
    }

    @GetMapping("/audit-ledger")
    @PreAuthorize("@supportSecurityEvaluator.canViewPrivacyDashboard()")
    public ResponseEntity<ApiResponse<List<PrivacyAuditDto>>> getAuditLedger() {
        List<PrivacyAuditDto> ledger = privacyService.getAuditLedger();
        return ResponseEntity.ok(ApiResponse.success("Privacy audit ledger retrieved successfully", ledger));
    }
}


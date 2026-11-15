package com.hyrrapp.common.accessibility.controller;

import com.hyrrapp.common.accessibility.dto.*;
import com.hyrrapp.common.accessibility.service.AccessibilityComplianceService;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/accessibility")
@RequiredArgsConstructor
public class AccessibilityComplianceController {

    private final AccessibilityComplianceService accessibilityService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<AccessibilityCatalogDto>> getCatalog() {
        AccessibilityCatalogDto catalog = accessibilityService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Accessibility catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewAccessibilityDashboard()")
    public ResponseEntity<ApiResponse<AccessibilitySummaryDto>> getSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        AccessibilitySummaryDto summary = accessibilityService.getSummary();
        return ResponseEntity.ok(ApiResponse.success("Accessibility summary metrics retrieved successfully", summary));
    }

    @GetMapping("/rules")
    @PreAuthorize("@supportSecurityEvaluator.canViewAccessibilityDashboard()")
    public ResponseEntity<ApiResponse<List<AccessibilityAuditRuleDto>>> getAllRules(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<AccessibilityAuditRuleDto> rules = accessibilityService.getAllRules();
        return ResponseEntity.ok(ApiResponse.success("Accessibility rules retrieved successfully", rules));
    }

    @GetMapping("/rules/{ruleId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAccessibilityDashboard()")
    public ResponseEntity<ApiResponse<AccessibilityAuditRuleDto>> getRuleById(
            @PathVariable String ruleId,
            @AuthenticationPrincipal UserPrincipal principal) {
        AccessibilityAuditRuleDto rule = accessibilityService.getRuleById(ruleId);
        return ResponseEntity.ok(ApiResponse.success("Accessibility rule retrieved successfully", rule));
    }

    @GetMapping("/evaluations")
    @PreAuthorize("@supportSecurityEvaluator.canViewAccessibilityDashboard()")
    public ResponseEntity<ApiResponse<List<AccessibilityEvaluationDto>>> getAllEvaluations(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<AccessibilityEvaluationDto> list = accessibilityService.getAllEvaluations();
        return ResponseEntity.ok(ApiResponse.success("Accessibility evaluations retrieved successfully", list));
    }

    @GetMapping("/evaluations/{evaluationId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAccessibilityDashboard()")
    public ResponseEntity<ApiResponse<AccessibilityEvaluationDto>> getEvaluationById(
            @PathVariable String evaluationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        AccessibilityEvaluationDto eval = accessibilityService.getEvaluationById(evaluationId);
        return ResponseEntity.ok(ApiResponse.success("Accessibility evaluation retrieved successfully", eval));
    }

    @PostMapping("/evaluations/scan")
    @PreAuthorize("@supportSecurityEvaluator.canRunAccessibilityAudit()")
    public ResponseEntity<ApiResponse<AccessibilityEvaluationDto>> runScan(
            @Valid @RequestBody RunAccessibilityScanRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        AccessibilityEvaluationDto result = accessibilityService.runAccessibilityScan(request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Accessibility scan completed successfully", result));
    }

    @GetMapping("/issues")
    @PreAuthorize("@supportSecurityEvaluator.canViewAccessibilityDashboard()")
    public ResponseEntity<ApiResponse<List<AccessibilityIssueDto>>> getAllIssues(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String wcagCriterion,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<AccessibilityIssueDto> list = accessibilityService.getAllIssues(status, severity, wcagCriterion);
        return ResponseEntity.ok(ApiResponse.success("Accessibility issues retrieved successfully", list));
    }

    @GetMapping("/issues/{issueId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAccessibilityDashboard()")
    public ResponseEntity<ApiResponse<AccessibilityIssueDto>> getIssueById(
            @PathVariable String issueId,
            @AuthenticationPrincipal UserPrincipal principal) {
        AccessibilityIssueDto issue = accessibilityService.getIssueById(issueId);
        return ResponseEntity.ok(ApiResponse.success("Accessibility issue retrieved successfully", issue));
    }

    @PostMapping("/issues")
    @PreAuthorize("@supportSecurityEvaluator.canManageAccessibilityIssues()")
    public ResponseEntity<ApiResponse<AccessibilityIssueDto>> createIssue(
            @Valid @RequestBody CreateAccessibilityIssueRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        AccessibilityIssueDto issue = accessibilityService.createIssue(request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Accessibility issue logged successfully", issue));
    }

    @PutMapping("/issues/{issueId}/remediate")
    @PreAuthorize("@supportSecurityEvaluator.canManageAccessibilityIssues()")
    public ResponseEntity<ApiResponse<AccessibilityRemediationDto>> remediateIssue(
            @PathVariable String issueId,
            @Valid @RequestBody RemediateIssueRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        AccessibilityRemediationDto rem = accessibilityService.remediateIssue(issueId, request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Accessibility issue remediation recorded successfully", rem));
    }

    @PutMapping("/issues/{issueId}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canManageAccessibilityIssues()")
    public ResponseEntity<ApiResponse<AccessibilityIssueDto>> verifyIssue(
            @PathVariable String issueId,
            @RequestBody(required = false) VerifyIssueRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        VerifyIssueRequest req = request != null ? request : new VerifyIssueRequest();
        AccessibilityIssueDto verified = accessibilityService.verifyIssue(issueId, req, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Accessibility issue verified successfully", verified));
    }

    @GetMapping("/preferences/{username}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAccessibilityDashboard()")
    public ResponseEntity<ApiResponse<AccessibilityUserPreferenceDto>> getUserPreference(
            @PathVariable String username,
            @AuthenticationPrincipal UserPrincipal principal) {
        AccessibilityUserPreferenceDto pref = accessibilityService.getUserPreference(username);
        return ResponseEntity.ok(ApiResponse.success("User accessibility preferences retrieved successfully", pref));
    }

    @PostMapping("/preferences")
    @PreAuthorize("@supportSecurityEvaluator.canSaveAccessibilityPreference()")
    public ResponseEntity<ApiResponse<AccessibilityUserPreferenceDto>> saveUserPreference(
            @Valid @RequestBody SaveUserPreferenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        AccessibilityUserPreferenceDto pref = accessibilityService.saveUserPreference(request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("User accessibility preferences saved successfully", pref));
    }

    @GetMapping("/audit-ledger")
    @PreAuthorize("@supportSecurityEvaluator.canViewAccessibilityDashboard()")
    public ResponseEntity<ApiResponse<List<AccessibilityAuditLedgerDto>>> getAuditLedger(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<AccessibilityAuditLedgerDto> list = accessibilityService.getAuditLedger();
        return ResponseEntity.ok(ApiResponse.success("Accessibility audit ledger retrieved successfully", list));
    }

    private String getPrimaryRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null || principal.getAuthorities().isEmpty()) {
            return "ROLE_USER";
        }
        return principal.getAuthorities().iterator().next().getAuthority();
    }
}


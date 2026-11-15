package com.hyrrapp.common.workflow.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.workflow.dto.*;
import com.hyrrapp.common.workflow.service.SupportWorkflowVerificationService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Enterprise Support Workflow Verification & Role Lifecycle Controller (Module 116).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/workflow-verification")
@CrossOrigin(origins = "*", allowedHeaders = "*")
@RequiredArgsConstructor
public class SupportWorkflowVerificationController {

    private final SupportWorkflowVerificationService verificationService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<WorkflowVerificationCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested workflow verification catalog",
                principal != null ? principal.getUsername() : "system");
        WorkflowVerificationCatalogDto catalog = verificationService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Workflow verification catalog loaded", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<WorkflowVerificationSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested workflow verification dashboard summary",
                principal != null ? principal.getUsername() : "system");
        WorkflowVerificationSummaryDto summary = verificationService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Workflow verification summary loaded", summary));
    }

    @GetMapping("/matrix")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<List<WorkflowRoleMatrixDto>>> getRoleMatrix(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested support role matrix",
                principal != null ? principal.getUsername() : "system");
        List<WorkflowRoleMatrixDto> matrix = verificationService.getRoleMatrix();
        return ResponseEntity.ok(ApiResponse.success("Support role matrix retrieved", matrix));
    }

    @GetMapping("/matrix/{roleName}")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<WorkflowRoleMatrixDto>> getRole(
            @PathVariable String roleName,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested role details for {}",
                principal != null ? principal.getUsername() : "system", roleName);
        WorkflowRoleMatrixDto role = verificationService.getRole(roleName);
        return ResponseEntity.ok(ApiResponse.success("Role details retrieved", role));
    }

    @GetMapping("/runs")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<List<WorkflowVerificationRunDto>>> getAllRuns(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested all verification runs",
                principal != null ? principal.getUsername() : "system");
        List<WorkflowVerificationRunDto> runs = verificationService.getAllRuns();
        return ResponseEntity.ok(ApiResponse.success("Verification runs retrieved", runs));
    }

    @GetMapping("/runs/{runId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<WorkflowVerificationRunDto>> getRun(
            @PathVariable String runId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested verification run: {}",
                principal != null ? principal.getUsername() : "system", runId);
        WorkflowVerificationRunDto run = verificationService.getRun(runId);
        return ResponseEntity.ok(ApiResponse.success("Verification run retrieved", run));
    }

    @GetMapping("/runs/{runId}/records")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<List<WorkflowExecutionRecordDto>>> getRunRecords(
            @PathVariable String runId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested records for run: {}",
                principal != null ? principal.getUsername() : "system", runId);
        List<WorkflowExecutionRecordDto> records = verificationService.getRunRecords(runId);
        return ResponseEntity.ok(ApiResponse.success("Execution records retrieved", records));
    }

    @PostMapping("/runs/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteWorkflowVerification()")
    public ResponseEntity<ApiResponse<WorkflowVerificationRunDto>> triggerVerificationRun(
            @RequestBody(required = false) TriggerVerificationRunRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "sre-quality-architect";
        log.info("User [{}] triggering workflow verification run in env {}",
                actor, request != null ? request.getTargetEnvironment() : "STAGING");
        WorkflowVerificationRunDto run = verificationService.triggerVerificationRun(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Workflow verification suite executed successfully", run));
    }

    @PostMapping("/verify/role-access")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<RolePermissionCheckDto>> verifyRoleAccess(
            @RequestParam String roleName,
            @RequestParam String action,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] verifying role access: role={}, action={}",
                principal != null ? principal.getUsername() : "system", roleName, action);
        RolePermissionCheckDto result = verificationService.verifyRoleAccess(roleName, action);
        return ResponseEntity.ok(ApiResponse.success("Role permission evaluated", result));
    }

    @PostMapping("/verify/ticket-lifecycle")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<TicketLifecycleVerificationDto>> verifyTicketLifecycle(
            @RequestParam String fromStatus,
            @RequestParam String toStatus,
            @RequestParam(required = false, defaultValue = "ROLE_SUPPORT_AGENT") String role,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] verifying lifecycle transition: from={}, to={}, role={}",
                principal != null ? principal.getUsername() : "system", fromStatus, toStatus, role);
        TicketLifecycleVerificationDto result = verificationService.verifyTicketLifecycleTransition(fromStatus, toStatus, role);
        return ResponseEntity.ok(ApiResponse.success("Ticket lifecycle transition evaluated", result));
    }

    @GetMapping("/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewWorkflowVerificationDashboard()")
    public ResponseEntity<ApiResponse<List<WorkflowVerificationAuditDto>>> getAuditEvents(
            @RequestParam(required = false) String runId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested verification audit events for run: {}",
                principal != null ? principal.getUsername() : "system", runId);
        List<WorkflowVerificationAuditDto> events = (runId != null && !runId.isBlank() && !"ALL".equalsIgnoreCase(runId.trim()))
                ? verificationService.getAuditEvents(runId.trim())
                : verificationService.getAllAuditEvents();
        return ResponseEntity.ok(ApiResponse.success("Workflow verification audit trail retrieved", events));
    }
}


package com.hyrrapp.common.recovery.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.recovery.dto.*;
import com.hyrrapp.common.recovery.service.SupportBackupRecoveryService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Enterprise Backup, Disaster Recovery & Recovery Verification Controller (Module 110).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/recovery")
@RequiredArgsConstructor
public class SupportBackupRecoveryController {

    private final SupportBackupRecoveryService recoveryService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecoveryDashboard()")
    public ResponseEntity<ApiResponse<BackupRecoveryCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested backup recovery catalog",
                principal != null ? principal.getUsername() : "system");
        BackupRecoveryCatalogDto catalog = recoveryService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Backup and recovery catalog retrieved", catalog));
    }

    @GetMapping("/readiness/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecoveryDashboard()")
    public ResponseEntity<ApiResponse<RecoveryReadinessSummaryDto>> getReadinessSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        RecoveryReadinessSummaryDto summary = recoveryService.getReadinessSummary();
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery readiness summary retrieved", summary));
    }

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<BackupPolicyDto>>> listPolicies() {
        List<BackupPolicyDto> policies = recoveryService.listPolicies();
        return ResponseEntity.ok(ApiResponse.success("Backup policies retrieved", policies));
    }

    @GetMapping("/policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecoveryDashboard()")
    public ResponseEntity<ApiResponse<BackupPolicyDto>> getPolicy(@PathVariable String policyId) {
        BackupPolicyDto policy = recoveryService.getPolicy(policyId);
        return ResponseEntity.ok(ApiResponse.success("Backup policy retrieved", policy));
    }

    @PostMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackupPolicies()")
    public ResponseEntity<ApiResponse<BackupPolicyDto>> createPolicy(
            @Valid @RequestBody CreateBackupPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        BackupPolicyDto created = recoveryService.createPolicy(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Backup policy created successfully", created));
    }

    @PutMapping("/policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackupPolicies()")
    public ResponseEntity<ApiResponse<BackupPolicyDto>> updatePolicy(
            @PathVariable String policyId,
            @Valid @RequestBody UpdateBackupPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        BackupPolicyDto updated = recoveryService.updatePolicy(policyId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Backup policy updated successfully", updated));
    }

    @GetMapping("/executions")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<BackupExecutionDto>>> listExecutions() {
        List<BackupExecutionDto> executions = recoveryService.listExecutions();
        return ResponseEntity.ok(ApiResponse.success("Backup execution history retrieved", executions));
    }

    @PostMapping("/executions/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteBackup()")
    public ResponseEntity<ApiResponse<BackupExecutionDto>> triggerBackup(
            @Valid @RequestBody TriggerBackupRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        BackupExecutionDto result = recoveryService.triggerBackup(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Backup job executed successfully", result));
    }

    @GetMapping("/objectives")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<RecoveryObjectiveDto>>> listObjectives() {
        List<RecoveryObjectiveDto> objectives = recoveryService.listObjectives();
        return ResponseEntity.ok(ApiResponse.success("Recovery objectives (RPO/RTO) retrieved", objectives));
    }

    @PutMapping("/objectives/{objectiveId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackupPolicies()")
    public ResponseEntity<ApiResponse<RecoveryObjectiveDto>> updateObjective(
            @PathVariable String objectiveId,
            @Valid @RequestBody UpdateRecoveryObjectiveRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        RecoveryObjectiveDto updated = recoveryService.updateObjective(objectiveId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Recovery objective updated successfully", updated));
    }

    @GetMapping("/plans")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<RecoveryPlanDto>>> listRecoveryPlans() {
        List<RecoveryPlanDto> plans = recoveryService.listRecoveryPlans();
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery plans retrieved", plans));
    }

    @GetMapping("/plans/{planId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecoveryDashboard()")
    public ResponseEntity<ApiResponse<RecoveryPlanDto>> getRecoveryPlan(@PathVariable String planId) {
        RecoveryPlanDto plan = recoveryService.getRecoveryPlan(planId);
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery plan retrieved", plan));
    }

    @PostMapping("/plans")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackupPolicies()")
    public ResponseEntity<ApiResponse<RecoveryPlanDto>> createRecoveryPlan(
            @Valid @RequestBody CreateRecoveryPlanRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        RecoveryPlanDto created = recoveryService.createRecoveryPlan(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Disaster recovery plan created successfully", created));
    }

    @PostMapping("/plans/{planId}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveRecoveryPlan()")
    public ResponseEntity<ApiResponse<RecoveryPlanDto>> approveRecoveryPlan(
            @PathVariable String planId,
            @Valid @RequestBody ApproveRecoveryPlanRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String approver = principal != null ? principal.getUsername() : "approver";
        RecoveryPlanDto updated = recoveryService.approveRecoveryPlan(planId, request, approver);
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery plan decision recorded", updated));
    }

    @GetMapping("/drills")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<RecoveryDrillDto>>> listRecoveryDrills() {
        List<RecoveryDrillDto> drills = recoveryService.listRecoveryDrills();
        return ResponseEntity.ok(ApiResponse.success("Recovery drill history retrieved", drills));
    }

    @PostMapping("/drills/execute")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteRecoveryDrill()")
    public ResponseEntity<ApiResponse<RecoveryDrillDto>> executeRecoveryDrill(
            @Valid @RequestBody ExecuteRecoveryDrillRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        RecoveryDrillDto result = recoveryService.executeRecoveryDrill(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Recovery drill executed successfully", result));
    }
}


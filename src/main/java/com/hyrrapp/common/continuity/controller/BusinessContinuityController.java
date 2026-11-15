package com.hyrrapp.common.continuity.controller;

import com.hyrrapp.common.continuity.dto.*;
import com.hyrrapp.common.continuity.service.BusinessContinuityService;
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
@RequestMapping("/api/v1/support/continuity")
@RequiredArgsConstructor
public class BusinessContinuityController {

    private final BusinessContinuityService continuityService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<ContinuityCatalogDto>> getCatalog() {
        ContinuityCatalogDto catalog = continuityService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Business continuity catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<ContinuitySummaryDto>> getSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        ContinuitySummaryDto summary = continuityService.getSummary(principal);
        return ResponseEntity.ok(ApiResponse.success("Continuity summary metrics retrieved successfully", summary));
    }

    @GetMapping("/bia-functions")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<List<ContinuityBiaFunctionDto>>> listBiaFunctions(
            @RequestParam(required = false) String tier,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContinuityBiaFunctionDto> list = continuityService.listBiaFunctions(tier, principal);
        return ResponseEntity.ok(ApiResponse.success("BIA functions retrieved successfully", list));
    }

    @GetMapping("/objectives")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<List<ContinuityRecoveryObjectiveDto>>> listRecoveryObjectives(
            @RequestParam(required = false) String approvalStatus,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContinuityRecoveryObjectiveDto> list = continuityService.listRecoveryObjectives(approvalStatus, principal);
        return ResponseEntity.ok(ApiResponse.success("Recovery objectives retrieved successfully", list));
    }

    @PostMapping("/objectives/{objectiveId}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveRecoveryObjective()")
    public ResponseEntity<ApiResponse<ContinuityRecoveryObjectiveDto>> approveRecoveryObjective(
            @PathVariable String objectiveId,
            @Valid @RequestBody ApproveObjectiveRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ContinuityRecoveryObjectiveDto updated = continuityService.approveRecoveryObjective(objectiveId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Recovery objective approval status updated successfully", updated));
    }

    @GetMapping("/backups")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<List<ContinuityBackupInventoryDto>>> listBackupInventories(
            @RequestParam(required = false) String scope,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContinuityBackupInventoryDto> list = continuityService.listBackupInventories(scope, principal);
        return ResponseEntity.ok(ApiResponse.success("Backup inventory records retrieved successfully", list));
    }

    @PostMapping("/backups/{inventoryId}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteRecoveryDrill()")
    public ResponseEntity<ApiResponse<ContinuityBackupInventoryDto>> verifyBackupArtifact(
            @PathVariable String inventoryId,
            @RequestBody(required = false) VerifyBackupRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ContinuityBackupInventoryDto verified = continuityService.verifyBackupArtifact(inventoryId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Backup artifact verified successfully", verified));
    }

    @GetMapping("/scenarios")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<List<ContinuityScenarioDto>>> listScenarios(
            @RequestParam(required = false) String severity,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContinuityScenarioDto> list = continuityService.listScenarios(severity, principal);
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery scenarios retrieved successfully", list));
    }

    @GetMapping("/runbooks")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<List<ContinuityRunbookDto>>> listRunbooks(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContinuityRunbookDto> list = continuityService.listRunbooks(principal);
        return ResponseEntity.ok(ApiResponse.success("Recovery runbooks retrieved successfully", list));
    }

    @GetMapping("/runbooks/{runbookId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<ContinuityRunbookDto>> getRunbook(
            @PathVariable String runbookId,
            @AuthenticationPrincipal UserPrincipal principal) {
        ContinuityRunbookDto runbook = continuityService.getRunbook(runbookId, principal);
        return ResponseEntity.ok(ApiResponse.success("Recovery runbook details retrieved successfully", runbook));
    }

    @GetMapping("/drills")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<List<ContinuityDrillDto>>> listDrills(
            @RequestParam(required = false) String scenarioCode,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContinuityDrillDto> list = continuityService.listDrills(scenarioCode, principal);
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery drills retrieved successfully", list));
    }

    @PostMapping("/drills/execute")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteRecoveryDrill()")
    public ResponseEntity<ApiResponse<ContinuityDrillDto>> executeRecoveryDrill(
            @Valid @RequestBody ExecuteDrillRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ContinuityDrillDto drill = continuityService.executeRecoveryDrill(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Recovery drill executed and recorded successfully", drill));
    }

    @GetMapping("/readiness-checks")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<List<ContinuityReadinessCheckDto>>> listReadinessChecks(
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContinuityReadinessCheckDto> list = continuityService.listReadinessChecks(status, principal);
        return ResponseEntity.ok(ApiResponse.success("Readiness checklist items retrieved successfully", list));
    }

    @PostMapping("/readiness-checks/{checkId}/update")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateReadinessCheck()")
    public ResponseEntity<ApiResponse<ContinuityReadinessCheckDto>> updateReadinessCheck(
            @PathVariable String checkId,
            @Valid @RequestBody UpdateReadinessCheckRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ContinuityReadinessCheckDto updated = continuityService.updateReadinessCheck(checkId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Readiness check updated successfully", updated));
    }

    @GetMapping("/audit-ledger")
    @PreAuthorize("@supportSecurityEvaluator.canViewContinuityDashboard()")
    public ResponseEntity<ApiResponse<List<ContinuityAuditLedgerDto>>> getAuditLedger(
            @RequestParam(required = false) String entityId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContinuityAuditLedgerDto> list = continuityService.getAuditLedger(entityId, principal);
        return ResponseEntity.ok(ApiResponse.success("Continuity audit ledger entries retrieved successfully", list));
    }
}
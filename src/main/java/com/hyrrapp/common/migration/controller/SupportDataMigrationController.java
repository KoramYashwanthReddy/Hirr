package com.hyrrapp.common.migration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.migration.dto.*;
import com.hyrrapp.common.migration.service.SupportDataMigrationService;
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
 * Enterprise Data Migration, Reconciliation & Legacy Integration Controller (Module 114).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/data-migration")
@RequiredArgsConstructor
public class SupportDataMigrationController {

    private final SupportDataMigrationService dataMigrationService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewMigrationDashboard()")
    public ResponseEntity<ApiResponse<MigrationCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested migration catalog",
                principal != null ? principal.getUsername() : "system");
        MigrationCatalogDto catalog = dataMigrationService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Data migration catalog retrieved", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewMigrationDashboard()")
    public ResponseEntity<ApiResponse<MigrationDashboardSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        MigrationDashboardSummaryDto summary = dataMigrationService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Migration dashboard summary retrieved", summary));
    }

    @GetMapping("/definitions")
    @PreAuthorize("@supportSecurityEvaluator.canViewMigrationDashboard()")
    public ResponseEntity<ApiResponse<List<MigrationDefinitionDto>>> getAllDefinitions(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<MigrationDefinitionDto> list = dataMigrationService.getAllDefinitions();
        return ResponseEntity.ok(ApiResponse.success("Migration definitions retrieved successfully", list));
    }

    @GetMapping("/definitions/{migrationId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewMigrationDashboard()")
    public ResponseEntity<ApiResponse<MigrationDefinitionDto>> getDefinition(
            @PathVariable String migrationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        MigrationDefinitionDto dto = dataMigrationService.getDefinition(migrationId);
        return ResponseEntity.ok(ApiResponse.success("Migration definition retrieved successfully", dto));
    }

    @PostMapping("/definitions")
    @PreAuthorize("@supportSecurityEvaluator.canManageMigrations()")
    public ResponseEntity<ApiResponse<MigrationDefinitionDto>> createDefinition(
            @Valid @RequestBody CreateMigrationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "lead-architect";
        MigrationDefinitionDto created = dataMigrationService.createDefinition(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Migration definition created successfully", created));
    }

    @PostMapping("/definitions/{migrationId}/execute")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteMigration()")
    public ResponseEntity<ApiResponse<ExecuteMigrationResultDto>> executeMigration(
            @PathVariable String migrationId,
            @RequestBody(required = false) ExecuteMigrationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "sre-runner";
        ExecuteMigrationResultDto result = dataMigrationService.executeMigration(migrationId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Migration batch execution completed", result));
    }

    @GetMapping("/definitions/{migrationId}/batches")
    @PreAuthorize("@supportSecurityEvaluator.canViewMigrationDashboard()")
    public ResponseEntity<ApiResponse<List<MigrationBatchDto>>> getBatches(
            @PathVariable String migrationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<MigrationBatchDto> list = dataMigrationService.getBatches(migrationId);
        return ResponseEntity.ok(ApiResponse.success("Migration batches retrieved successfully", list));
    }

    @GetMapping("/definitions/{migrationId}/checkpoints")
    @PreAuthorize("@supportSecurityEvaluator.canViewMigrationDashboard()")
    public ResponseEntity<ApiResponse<MigrationCheckpointDto>> getCheckpoint(
            @PathVariable String migrationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        MigrationCheckpointDto dto = dataMigrationService.getCheckpoint(migrationId);
        return ResponseEntity.ok(ApiResponse.success("Migration checkpoint retrieved successfully", dto));
    }

    @GetMapping("/definitions/{migrationId}/records")
    @PreAuthorize("@supportSecurityEvaluator.canViewMigrationDashboard()")
    public ResponseEntity<ApiResponse<List<MigrationRecordDto>>> getRecords(
            @PathVariable String migrationId,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<MigrationRecordDto> list = dataMigrationService.getRecords(migrationId, status);
        return ResponseEntity.ok(ApiResponse.success("Migration records retrieved successfully", list));
    }

    @GetMapping("/reconciliations")
    @PreAuthorize("@supportSecurityEvaluator.canViewMigrationDashboard()")
    public ResponseEntity<ApiResponse<List<ReconciliationResultDto>>> getAllReconciliations(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ReconciliationResultDto> list = dataMigrationService.getAllReconciliations();
        return ResponseEntity.ok(ApiResponse.success("Reconciliations retrieved successfully", list));
    }

    @PostMapping("/reconciliations/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteMigration()")
    public ResponseEntity<ApiResponse<ReconciliationResultDto>> triggerReconciliation(
            @Valid @RequestBody TriggerReconciliationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "sre-runner";
        ReconciliationResultDto result = dataMigrationService.triggerReconciliation(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Reconciliation executed successfully", result));
    }

    @GetMapping("/cutovers")
    @PreAuthorize("@supportSecurityEvaluator.canViewMigrationDashboard()")
    public ResponseEntity<ApiResponse<List<CutoverReadinessDto>>> getAllCutovers(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<CutoverReadinessDto> list = dataMigrationService.getAllCutovers();
        return ResponseEntity.ok(ApiResponse.success("Cutover readiness records retrieved successfully", list));
    }

    @PostMapping("/cutovers/verify/{migrationId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageMigrations()")
    public ResponseEntity<ApiResponse<CutoverReadinessDto>> verifyCutoverReadiness(
            @PathVariable String migrationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        CutoverReadinessDto result = dataMigrationService.verifyCutoverReadiness(migrationId);
        return ResponseEntity.ok(ApiResponse.success("Cutover readiness evaluation completed", result));
    }

    @PostMapping("/cutovers/{cutoverId}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveCutover()")
    public ResponseEntity<ApiResponse<CutoverReadinessDto>> approveCutover(
            @PathVariable String cutoverId,
            @Valid @RequestBody ApproveCutoverRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "lead-architect";
        CutoverReadinessDto approved = dataMigrationService.approveCutover(cutoverId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Cutover approved successfully", approved));
    }
}


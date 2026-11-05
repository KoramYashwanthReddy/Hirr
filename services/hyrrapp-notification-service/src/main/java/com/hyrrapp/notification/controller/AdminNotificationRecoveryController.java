package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.recovery.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Module 38: Admin Controller for Disaster Recovery, Database Restoration & Operational Runbooks.
 * Exposes endpoints for recovery mode transitions, backup validation, delivery reconciliation,
 * and safe post-restore cache sanitization.
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/observability/recovery", "/api/v1/admin/observability/recovery"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
public class AdminNotificationRecoveryController {

    private final NotificationRecoveryStateService recoveryStateService;
    private final NotificationDeliveryReconciliationService reconciliationService;
    private final NotificationCacheReconstructionService cacheReconstructionService;
    private final PostgreSqlRestorationValidator restorationValidator;

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<NotificationRecoveryStateService.RecoveryStatusSummary>> getRecoveryStatus() {
        var summary = recoveryStateService.getStatusSummary();
        return ResponseEntity.ok(ApiResponse.success("Recovery status retrieved", summary));
    }

    @PostMapping("/mode")
    public ResponseEntity<ApiResponse<NotificationRecoveryStateService.RecoveryModeAuditEntry>> setRecoveryMode(
            @RequestParam NotificationRecoveryMode mode,
            @RequestParam(required = false, defaultValue = "OPERATOR_ADMIN") String actor,
            @RequestParam(required = false, defaultValue = "Operational disaster recovery intervention") String reason) {

        var auditEntry = recoveryStateService.setRecoveryMode(mode, actor, reason);
        return ResponseEntity.ok(ApiResponse.success("Recovery mode transitioned successfully", auditEntry));
    }

    @GetMapping("/audit-history")
    public ResponseEntity<ApiResponse<List<NotificationRecoveryStateService.RecoveryModeAuditEntry>>> getAuditHistory() {
        var history = recoveryStateService.getAuditHistory();
        return ResponseEntity.ok(ApiResponse.success("Recovery audit history retrieved", history));
    }

    @PostMapping("/reconcile")
    public ResponseEntity<ApiResponse<NotificationDeliveryReconciliationService.ReconciliationSummary>> reconcileInFlightDeliveries(
            @RequestParam(defaultValue = "100") int batchSize,
            @RequestParam(defaultValue = "15") int staleProcessingThresholdMinutes) {

        var summary = reconciliationService.reconcileInFlightDeliveries(batchSize, staleProcessingThresholdMinutes);
        return ResponseEntity.ok(ApiResponse.success("In-flight delivery reconciliation completed", summary));
    }

    @PostMapping("/validate-backup")
    public ResponseEntity<ApiResponse<PostgreSqlRestorationValidator.RestorationValidationResult>> validateBackupManifest(
            @RequestBody PostgreSqlBackupMetadata metadata) {

        // Validate manifest with placeholder byte validation
        byte[] sampleBytes = metadata.getChecksumSha256() != null ? new byte[]{0x01, 0x02} : new byte[0];
        var result = restorationValidator.validateBackup(metadata, sampleBytes);
        return ResponseEntity.ok(ApiResponse.success("Backup manifest validation completed", result));
    }

    @PostMapping("/evaluate-target")
    public ResponseEntity<ApiResponse<PostgreSqlRestorationValidator.RestorationSafetyResult>> evaluateRestorationTarget(
            @RequestParam String targetHost,
            @RequestParam int targetPort,
            @RequestParam String targetDb,
            @RequestParam(defaultValue = "false") boolean isolatedConfirmation) {

        var result = restorationValidator.evaluateRestorationSafety(targetHost, targetPort, targetDb, isolatedConfirmation);
        return ResponseEntity.ok(ApiResponse.success("Restoration safety evaluation completed", result));
    }

    @PostMapping("/cache-reconstruct")
    public ResponseEntity<ApiResponse<NotificationCacheReconstructionService.CacheReconstructionSummary>> reconstructCaches(
            @RequestBody(required = false) List<Long> userIds) {

        var summary = cacheReconstructionService.reconstructAndSanitizeCaches(userIds);
        return ResponseEntity.ok(ApiResponse.success("Cache sanitization and reconstruction completed", summary));
    }
}


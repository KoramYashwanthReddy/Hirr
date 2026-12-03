package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.persistence.migration.DataReconciliationService;
import com.hyrrapp.modules.persistence.migration.MigrationRecoveryEngine;
import com.hyrrapp.modules.persistence.migration.MigrationStatus;
import com.hyrrapp.modules.persistence.migration.ReconciliationSummary;
import com.hyrrapp.modules.persistence.migration.entity.MigrationLedgerEntity;
import com.hyrrapp.modules.persistence.migration.repository.MigrationLedgerRepository;
import com.hyrrapp.modules.persistence.ownership.DatabaseDomain;
import com.hyrrapp.modules.persistence.ownership.DatabaseOwnershipRegistry;
import com.hyrrapp.modules.persistence.ownership.TableOwnershipDescriptor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Super Admin Operational Controller for Service Data Isolation, Database Migration Governance & Recovery (Module 48).
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/migrations", "/api/super-admin/migrations"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminMigrationRecoveryController {

    private final MigrationLedgerRepository ledgerRepository;
    private final MigrationRecoveryEngine recoveryEngine;
    private final DatabaseOwnershipRegistry ownershipRegistry;
    private final DataReconciliationService reconciliationService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<MigrationLedgerEntity>>> listMigrations(
            @RequestParam(required = false) MigrationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<MigrationLedgerEntity> result = status != null
                ? ledgerRepository.findByStatus(status, pageRequest)
                : ledgerRepository.findAll(pageRequest);

        return ResponseEntity.ok(ApiResponse.success("Migration ledger records retrieved", result));
    }

    @GetMapping("/{migrationId}")
    public ResponseEntity<ApiResponse<MigrationLedgerEntity>> getMigrationDetail(@PathVariable String migrationId) {
        MigrationLedgerEntity record = recoveryEngine.getRecordOrThrow(migrationId);
        return ResponseEntity.ok(ApiResponse.success("Migration ledger record detail retrieved", record));
    }

    @PostMapping("/{migrationId}/resume")
    public ResponseEntity<ApiResponse<MigrationRecoveryEngine.ResumptionContext>> resumeMigration(
            @PathVariable String migrationId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "super-admin";
        log.info("Super admin [{}] triggered resume for migration [{}]", actor, migrationId);

        MigrationRecoveryEngine.ResumptionContext context = recoveryEngine.resumeInterruptedMigration(migrationId);
        return ResponseEntity.ok(ApiResponse.success("Migration resumed from checkpoint", context));
    }

    @PostMapping("/{migrationId}/manual-review")
    public ResponseEntity<ApiResponse<MigrationLedgerEntity>> flagForManualReview(
            @PathVariable String migrationId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "super-admin";
        String reason = (body != null && body.containsKey("reason"))
                ? body.get("reason")
                : "Flagged for operator review by " + actor;

        MigrationLedgerEntity record = recoveryEngine.markForManualReview(migrationId, reason);
        return ResponseEntity.ok(ApiResponse.success("Migration flagged for manual operator review", record));
    }

    @PostMapping("/{migrationId}/rollback")
    public ResponseEntity<ApiResponse<MigrationLedgerEntity>> rollbackMigration(
            @PathVariable String migrationId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "super-admin";
        String reason = (body != null && body.containsKey("reason"))
                ? body.get("reason")
                : "Compensating rollback triggered by " + actor;

        MigrationLedgerEntity record = recoveryEngine.recordRollback(migrationId, reason);
        return ResponseEntity.ok(ApiResponse.success("Migration marked as rolled back", record));
    }

    @GetMapping("/data-ownership/tables")
    public ResponseEntity<ApiResponse<Collection<TableOwnershipDescriptor>>> listTableOwnership() {
        Collection<TableOwnershipDescriptor> descriptors = ownershipRegistry.getAllDescriptors();
        return ResponseEntity.ok(ApiResponse.success("Authoritative table ownership descriptors retrieved", descriptors));
    }

    @GetMapping("/data-ownership/domains")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> listDomains() {
        List<Map<String, Object>> domains = Arrays.stream(DatabaseDomain.values()).map(d -> {
            Map<String, Object> map = new HashMap<>();
            map.put("domain", d.name());
            map.put("displayName", d.getDisplayName());
            map.put("targetSchema", d.getTargetSchema());
            map.put("description", d.getDescription());
            map.put("tables", ownershipRegistry.getTablesForDomain(d).stream()
                    .map(TableOwnershipDescriptor::getTableName).toList());
            return map;
        }).toList();

        return ResponseEntity.ok(ApiResponse.success("Canonical database domains retrieved", domains));
    }

    @PostMapping("/data-ownership/reconcile")
    public ResponseEntity<ApiResponse<ReconciliationSummary>> reconcileTable(
            @RequestBody Map<String, Object> req,
            Authentication auth
    ) {
        String tableName = (String) req.get("tableName");
        long sourceCount = req.containsKey("sourceCount") ? ((Number) req.get("sourceCount")).longValue() : 0L;
        long targetCount = req.containsKey("targetCount") ? ((Number) req.get("targetCount")).longValue() : 0L;
        long orphanedCount = req.containsKey("orphanedCount") ? ((Number) req.get("orphanedCount")).longValue() : 0L;

        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("tableName is required for reconciliation");
        }

        ReconciliationSummary summary = reconciliationService.reconcileTable(tableName, sourceCount, targetCount, orphanedCount);
        return ResponseEntity.ok(ApiResponse.success("Table reconciliation check completed", summary));
    }
}

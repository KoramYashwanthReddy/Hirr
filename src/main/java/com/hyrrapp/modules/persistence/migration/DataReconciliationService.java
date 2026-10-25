package com.hyrrapp.modules.persistence.migration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Enterprise data validation and reconciliation service for database migrations (Module 13).
 * Verifies record counts, referential integrity, and tenant isolation invariants between source and target datasets.
 */
@Service
@Slf4j
public class DataReconciliationService {

    /**
     * Reconciles record counts and orphaned references between source and target schemas.
     */
    public ReconciliationSummary reconcileTable(String tableName, long sourceCount, long targetCount, long orphanedCount) {
        long discrepancy = Math.abs(sourceCount - targetCount);

        ReconciliationSummary.ReconciliationStatus status;
        String notes;

        if (discrepancy > 0) {
            status = ReconciliationSummary.ReconciliationStatus.DISCREPANCY;
            notes = String.format("Source count (%d) and target count (%d) differ by %d records",
                    sourceCount, targetCount, discrepancy);
            log.warn("[DATA-RECONCILIATION-DISCREPANCY] Table {}: {}", tableName, notes);
        } else if (orphanedCount > 0) {
            status = ReconciliationSummary.ReconciliationStatus.ORPHANED_DATA;
            notes = String.format("Found %d orphaned records with invalid foreign-key references", orphanedCount);
            log.warn("[DATA-RECONCILIATION-ORPHANED] Table {}: {}", tableName, notes);
        } else {
            status = ReconciliationSummary.ReconciliationStatus.MATCHED;
            notes = String.format("Complete reconciliation: all %d records matched with zero orphaned references", sourceCount);
            log.info("[DATA-RECONCILIATION-SUCCESS] Table {}: {}", tableName, notes);
        }

        return ReconciliationSummary.builder()
                .datasetName(tableName)
                .sourceCount(sourceCount)
                .targetCount(targetCount)
                .orphanedCount(orphanedCount)
                .discrepancyCount(discrepancy)
                .status(status)
                .reconciledAt(LocalDateTime.now())
                .notes(notes)
                .build();
    }

    /**
     * Validates tenant isolation invariants during migration.
     * Verifies that all records in a tenant-scoped dataset belong exclusively to the expected tenant.
     */
    public boolean verifyTenantIsolationInvariant(String tableName, Long expectedTenantId, Long actualTenantId) {
        if (expectedTenantId == null || actualTenantId == null) {
            log.error("[TENANT-INTEGRITY-ERROR] Table {}: Tenant ID cannot be null (expected={}, actual={})",
                    tableName, expectedTenantId, actualTenantId);
            return false;
        }

        boolean matched = expectedTenantId.equals(actualTenantId);
        if (!matched) {
            log.error("[TENANT-ISOLATION-VIOLATION] Table {}: Data tenant mismatch detected! Expected {}, found {}",
                    tableName, expectedTenantId, actualTenantId);
        }
        return matched;
    }

    /**
     * Validates foreign-key consistency between parent and child tables.
     */
    public boolean verifyForeignKeyConsistency(String parentTable, String childTable, long parentCount, long childCount, long orphanedChildren) {
        if (orphanedChildren > 0) {
            log.error("[FK-INTEGRITY-VIOLATION] {} -> {}: Found {} orphaned child records referencing non-existent parent rows",
                    childTable, parentTable, orphanedChildren);
            return false;
        }
        log.info("[FK-INTEGRITY-OK] {} -> {}: Referential integrity verified (parents={}, children={})",
                childTable, parentTable, parentCount, childCount);
        return true;
    }
}

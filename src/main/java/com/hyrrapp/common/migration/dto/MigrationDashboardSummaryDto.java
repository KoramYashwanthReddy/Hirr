package com.hyrrapp.common.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationDashboardSummaryDto {
    private long totalMigrations;
    private long activeMigrations;
    private long completedMigrations;
    private long totalRecordsMigrated;
    private long totalRecordsQuarantined;
    private long totalReconciliations;
    private long cleanReconciliations;
    private long activeCutovers;
    private double overallReconciliationRate;
}


package com.hyrrapp.modules.support.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationGovernanceSummaryDto {
    private String framework;
    private String baselineScript;
    private String hibernateDdlAuto;
    private int totalRegisteredMigrations;
    private int appliedMigrations;
    private int pendingMigrations;
    private int failedMigrations;
    private int verifiedMigrations;
    private String latestSchemaVersion;
    private String currentAppVersion;
    private int expandPhaseCount;
    private int transitionPhaseCount;
    private int contractPhaseCount;
    private int lowRiskCount;
    private int mediumRiskCount;
    private int highRiskCount;
    private String schemaParityStatus;
    private List<String> ledgerTables;
}


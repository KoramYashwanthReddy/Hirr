package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralSchemaStatusDto {
    private String overallStatus;
    private String databaseEngine;
    private String migrationFramework;
    private String schemaSourceOfTruth;
    private int totalManagedTables;
    private int readyTablesCount;
    private int appliedMigrationsCount;
    private String latestAppliedVersion;
    private String latestAppliedScript;
    private LocalDateTime lastVerifiedAt;
    private boolean multiTenantIsolationVerified;
    private boolean decoupledRewardSchemaVerified;
    private boolean hibernateValidationCompatible;
    private List<ReferralTableMetadataDto> tables;
    private List<ReferralMigrationHistoryDto> migrations;
    private String readyForNextModule;
}


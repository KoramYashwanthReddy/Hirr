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
public class SchemaValidationReportDto {
    private String auditId;
    private String overallStatus;
    private int totalTablesChecked;
    private int totalEntitiesChecked;
    private int missingTablesCount;
    private int columnMismatchesCount;
    private int constraintMismatchesCount;
    private boolean driftDetected;
    private String auditSummary;
    private List<String> verifiedTables;
    private List<String> recommendations;
    private String executedAt;
}


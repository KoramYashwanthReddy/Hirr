package com.hyrrapp.common.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteMigrationResultDto {
    private String migrationId;
    private String status;
    private int batchesExecuted;
    private int recordsMigrated;
    private int recordsQuarantined;
    private int recordsSkipped;
    private String newCheckpointCursor;
    private long executionDurationMs;
    private String summaryMessage;
}


package com.hyrrapp.common.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationBatchDto {
    private String batchId;
    private String migrationId;
    private Integer batchSequence;
    private String status;
    private Integer recordsProcessed;
    private Integer recordsFailed;
    private Long durationMs;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
}


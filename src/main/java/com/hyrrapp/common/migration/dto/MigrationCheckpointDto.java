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
public class MigrationCheckpointDto {
    private String checkpointId;
    private String migrationId;
    private String cursorPosition;
    private Integer lastCommittedBatch;
    private Integer committedRecordCount;
    private Boolean isResumable;
    private String checkpointMetadata;
    private OffsetDateTime updatedAt;
}


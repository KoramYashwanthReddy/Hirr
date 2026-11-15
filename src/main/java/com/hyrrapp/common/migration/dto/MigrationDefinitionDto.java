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
public class MigrationDefinitionDto {
    private String migrationId;
    private String name;
    private String sourceType;
    private String sourceIdentifier;
    private String targetDomain;
    private String mappingVersion;
    private String transformationVersion;
    private Integer batchSize;
    private String status;
    private Integer totalRecordsExpected;
    private String createdBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}


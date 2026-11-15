package com.hyrrapp.common.migration.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateMigrationRequest {
    @NotBlank
    private String migrationId;
    @NotBlank
    private String name;
    private String sourceType;
    @NotBlank
    private String sourceIdentifier;
    private String targetDomain;
    private String mappingVersion;
    private String transformationVersion;
    private Integer batchSize;
    private Integer totalRecordsExpected;
}


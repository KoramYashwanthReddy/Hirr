package com.hyrrapp.modules.support.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SchemaCompatibilityDto {
    private String appVersion;
    private String minSchemaVersion;
    private String maxSchemaVersion;
    private String status;
    private boolean breakingChanges;
    private String expandContractStage;
    private String recommendations;
}


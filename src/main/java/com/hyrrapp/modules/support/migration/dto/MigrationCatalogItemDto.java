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
public class MigrationCatalogItemDto {
    private String id;
    private String version;
    private String name;
    private String domain;
    private String phase;
    private String riskLevel;
    private String status;
    private String scriptPath;
    private String description;
    private List<String> affectsTables;
    private String rollbackStrategy;
    private List<String> compatibleAppVersions;
    private String sqlPreview;
}


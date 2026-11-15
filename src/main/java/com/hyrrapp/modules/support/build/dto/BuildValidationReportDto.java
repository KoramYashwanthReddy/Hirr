package com.hyrrapp.modules.support.build.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BuildValidationReportDto {
    private boolean valid;
    private int totalProjectsChecked;
    private int totalDependenciesChecked;
    private int totalRulesEnforced;
    private int circularDependencyCount;
    private int forbiddenDependencyCount;
    private int metadataErrorCount;
    private List<String> issues;
}


package com.hyrrapp.modules.support.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowAdminOverviewDto {
    private int totalConfigurations;
    private int publishedConfigurations;
    private int draftConfigurations;
    private int validatedConfigurations;
    private int totalVersions;
    private int totalAuditEventsRecorded;
    private Map<String, Integer> configurationsByType;
}


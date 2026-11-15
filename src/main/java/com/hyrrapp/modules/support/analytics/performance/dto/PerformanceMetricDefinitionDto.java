package com.hyrrapp.modules.support.analytics.performance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PerformanceMetricDefinitionDto {
    private String metricKey;
    private String displayName;
    private String dimension; // AGENT, TEAM, QUEUE, DEPARTMENT, CROSS_DIMENSIONAL
    private String category;
    private String formula;
    private String description;
    private String attributionRule;
    private String limitations;
}


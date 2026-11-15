package com.hyrrapp.modules.support.analytics.intelligence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntelligenceMetricDefinitionDto {
    private String metricKey;
    private String displayName;
    private String category;
    private String formula;
    private String denominatorDefinition;
    private String attributionRule;
    private String limitations;
}


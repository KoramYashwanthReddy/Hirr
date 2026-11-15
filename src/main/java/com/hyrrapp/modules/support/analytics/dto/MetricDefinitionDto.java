package com.hyrrapp.modules.support.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricDefinitionDto {
    private String metricKey;
    private String displayName;
    private String category;
    private String description;
    private String formula;
    private String sourceTable;
    private String unit;
}


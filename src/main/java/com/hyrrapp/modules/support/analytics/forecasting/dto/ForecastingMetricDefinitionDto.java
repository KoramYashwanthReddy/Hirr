package com.hyrrapp.modules.support.analytics.forecasting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ForecastingMetricDefinitionDto {

    private String metricKey;
    private String displayName;
    private String category;
    private String formula;
    private String description;
    private String limitations;
}


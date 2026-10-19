package com.hyrrapp.modules.recommendation.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Metric catalog item defining business meaning, formula, data source, and known limitations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricDefinitionDto {
    private String metricCode;
    private String name;
    private String category; // EXPOSURE, ENGAGEMENT, OUTCOME, QUALITY, PERFORMANCE
    private String businessMeaning;
    private String formula;
    private String dataSource;
    private int minSampleSize;
    private boolean directObservation; // true if directly observed, false if proxy
    private List<String> authorizedAudience;
    private String knownLimitations;
}

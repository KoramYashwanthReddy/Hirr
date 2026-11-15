package com.hyrrapp.modules.support.analytics.bi.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BiKpiValueDto {
    private String metricKey;
    private String label;
    private Double value;
    private String formattedValue;
    private Double previousValue;
    private Double deltaValue;
    private Double deltaPercent;
    private String trendDirection; // UP, DOWN, FLAT, NOT_APPLICABLE
    private long sampleSize;
    private String dataStatus; // AVAILABLE, INSUFFICIENT_SAMPLE, UNAVAILABLE_NO_ELIGIBLE_RECORDS
    private String unit;
    private String explanation;
}


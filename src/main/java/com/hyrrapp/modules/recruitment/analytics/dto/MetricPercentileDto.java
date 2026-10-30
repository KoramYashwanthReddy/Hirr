package com.hyrrapp.modules.recruitment.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricPercentileDto {
    private Double mean;
    private Double median;
    private Double p75;
    private Double p90;
    private Double min;
    private Double max;
    private int sampleSize;
}


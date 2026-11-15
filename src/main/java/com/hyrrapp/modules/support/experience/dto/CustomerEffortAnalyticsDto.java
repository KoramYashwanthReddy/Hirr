package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerEffortAnalyticsDto {
    private Double averageScore;
    private Double normalizedScore; // 0-100 scale
    private String configuredDirection; // HIGHER_IS_EASIER, HIGHER_IS_MORE_EFFORT
    private String directionExplanation;
    private Long sampleSize;
    private Map<Integer, Long> scoreDistribution; // score -> count
    private Map<String, Double> categoryAverages;
    private Boolean insufficientData;
}


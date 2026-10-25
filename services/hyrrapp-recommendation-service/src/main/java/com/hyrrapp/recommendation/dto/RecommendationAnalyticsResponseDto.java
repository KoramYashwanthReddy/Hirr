package com.hyrrapp.recommendation.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationAnalyticsResponseDto {

    private String primaryAlgorithmVersion;
    private LocalDateTime generatedAt;
    private RecommendationMetricWindowDto last7Days;
    private RecommendationMetricWindowDto last30Days;
    private RecommendationMetricWindowDto last90Days;
    private RecommendationMetricWindowDto allTime;
    private Map<String, Double> conversionByAlgorithmVersion;
    private List<String> operationalInsights;
}

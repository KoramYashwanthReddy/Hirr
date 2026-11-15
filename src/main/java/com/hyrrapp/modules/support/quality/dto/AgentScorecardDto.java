package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentScorecardDto {
    private Long agentId;
    private String agentName;
    private String reportingPeriod; // CURRENT_MONTH, PREVIOUS_MONTH, LAST_30_DAYS, LAST_90_DAYS, CUSTOM
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private Integer totalEligibleReviews;
    private Double averageQualityScore;
    private Double medianQualityScore;
    private Double passRatePercentage;
    private Integer criticalFailuresCount;
    private Double criticalFailureRate;
    private Boolean insufficientData;
    private Map<String, Double> categoryAverages; // Category -> Average score %
    private Map<String, Integer> accuracyDistribution; // Outcome -> Count
    private Map<String, Integer> reviewStatusCounts;
}


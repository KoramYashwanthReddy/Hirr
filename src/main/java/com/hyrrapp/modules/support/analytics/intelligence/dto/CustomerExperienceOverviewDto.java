package com.hyrrapp.modules.support.analytics.intelligence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerExperienceOverviewDto {
    private long totalFeedbackResponses;
    private Double feedbackResponseRatePercent;
    private Double averageCsat;
    private Double positiveCsatPercent;
    private Double neutralCsatPercent;
    private Double negativeCsatPercent;
    private Map<Integer, Long> csatRatingDistribution;
    private Double customerEffortAverage;
    private Map<String, Long> customerEffortDistribution;
    private long repeatContactCustomersCount;
    private Double repeatContactRatePercent;
    private String dataCompleteness;
}


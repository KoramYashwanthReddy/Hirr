package com.hyrrapp.modules.candidate.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResponseTimeMetricsDto {
    private Long candidateId;
    private int totalApplicationsSampled;
    private int applicationsWithResponse;
    private int applicationsAwaitingResponse;

    private Double avgDaysToFirstResponse;
    private Double medianDaysToFirstResponse;
    private Double minDaysToFirstResponse;
    private Double maxDaysToFirstResponse;

    private Double avgDaysToFirstInterview;
    private Double avgDaysToFinalDecision;

    // Response time distribution buckets:
    // e.g. "UNDER_3_DAYS", "DAYS_3_TO_7", "DAYS_8_TO_14", "DAYS_15_TO_30", "OVER_30_DAYS"
    private Map<String, Long> responseTimeBuckets;
    private String methodologyNote;
}


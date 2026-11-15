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
public class SlaIntelligenceOverviewDto {
    private long totalEligibleTickets;
    private long compliantTickets;
    private long breachedTickets;
    private Double complianceRatePercent;
    private long firstResponseCompliantCount;
    private long firstResponseEligibleCount;
    private Double firstResponseComplianceRatePercent;
    private long resolutionCompliantCount;
    private long resolutionEligibleCount;
    private Double resolutionComplianceRatePercent;
    private long approachingDeadlineCount;
    private long excludedUnknownOutcomeCount;
    private Map<String, Long> breachesByPriority;
    private Map<String, Long> breachesByCategory;
    private Map<String, Long> breachesByQueue;
    private String dataCompleteness;
}


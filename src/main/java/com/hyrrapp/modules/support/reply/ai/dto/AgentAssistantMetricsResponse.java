package com.hyrrapp.modules.support.reply.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentAssistantMetricsResponse {
    private long totalDraftsGenerated;
    private long totalDraftsInserted;
    private long totalSummariesGenerated;
    private long totalRecommendationsGenerated;
    private long totalRecommendationsAccepted;
    private double draftAdoptionRatePercentage;
    private double recommendationAcceptanceRatePercentage;
    private Map<String, Long> refinementDistribution;
}


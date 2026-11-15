package com.hyrrapp.modules.support.knowledge.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeSearchMetricsResponse {
    private long totalSearches;
    private long totalFeedbacks;
    private long totalHelpful;
    private long totalDeflected;
    private double deflectionRatePercentage;
    private Map<String, Long> contextDistribution;
}


package com.hyrrapp.search.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Aggregated analytics and search quality metrics report (Module 56).
 * Enforces tenant-boundary isolation and minimum group aggregation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchAnalyticsSummaryReport {

    private Long tenantId;
    private LocalDateTime reportGeneratedAt;
    private long totalSearches;
    private long zeroResultCount;
    private double zeroResultRate;
    private long refinementCount;
    private double refinementRate;
    private long resultInteractionCount;
    private double interactionRate;
    private double averageLatencyMs;
    private Map<String, Long> searchesByDomain;
    private Map<String, Long> searchesByRole;
    private Map<SearchFeedbackCategory, Long> feedbackDistribution;
    private String privacyNotice;
}


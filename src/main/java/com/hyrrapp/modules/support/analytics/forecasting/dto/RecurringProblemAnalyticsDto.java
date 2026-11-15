package com.hyrrapp.modules.support.analytics.forecasting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecurringProblemAnalyticsDto {

    private int totalRecurringIssues;
    private long totalImpactedTickets;
    private int candidateCount;
    private int confirmedProblemCount;

    private List<RecurringIssueItemDto> issues;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecurringIssueItemDto {
        private String issueId;
        private String issueKey;
        private String title;
        private String category;
        private long ticketCount;
        private String trendDirection; // INCREASING, STABLE, DECREASING
        private Map<String, Long> priorityDistribution;
        private String problemLinkStatus; // LINKED_CONFIRMED, CANDIDATE_GROUP, UNLINKED
        private boolean isCandidate;
        private Double similarityConfidence;
        private String reviewStatus; // PENDING_REVIEW, CONFIRMED, REJECTED
    }
}


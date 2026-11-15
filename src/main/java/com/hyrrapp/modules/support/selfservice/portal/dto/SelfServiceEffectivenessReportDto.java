package com.hyrrapp.modules.support.selfservice.portal.dto;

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
public class SelfServiceEffectivenessReportDto {
    private long totalPublishedArticles;
    private long totalDraftArticles;
    private long overdueReviewArticlesCount;
    private long totalSearchesExecuted;
    private long zeroResultSearchesCount;
    private long totalTroubleshootingSessions;
    private long userConfirmedResolutionsCount;
    private long escalatedSessionsCount;
    private long abandonedSessionsCount;
    private long totalDirectEscalations;
    private List<Map<String, Object>> zeroResultQueries;
    private List<Map<String, Object>> articlesWithNegativeFeedback;
    private List<Map<String, Object>> overdueReviewArticles;
    private List<Map<String, Object>> highEscalationFlows;
}


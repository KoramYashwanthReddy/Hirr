package com.hyrrapp.modules.support.knowledge.quality.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeQualityDashboardDto {
    private long totalEligibleArticles;
    private long articlesDueSoon;
    private long articlesOverdue;
    private long openFindingsCount;
    private long criticalFindingsCount;
    private long newFeedbackCount;
    private long openGapsCount;
    private long openActionsCount;
    private double averageQualityScore;
    private double averageHelpfulnessPercentage;

    // Deflection integration from Module 59
    private long totalTroubleshootingSessions;
    private long confirmedTroubleshootingResolutions;
    private double troubleshootingDeflectionRate;

    @Builder.Default
    private Map<String, Long> qualityStatusDistribution = new HashMap<>();

    @Builder.Default
    private List<QualityScoreDto> lowestScoringArticles = new ArrayList<>();
}


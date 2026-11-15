package com.hyrrapp.modules.support.knowledge.quality.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContentEffectivenessAnalyticsDto {
    private String period; // 7d, 30d, 90d, all
    private long totalArticleViews;
    private long totalFeedbackSubmissions;
    private long helpfulFeedbackCount;
    private long notHelpfulFeedbackCount;
    private double overallHelpfulnessRate;
    private double feedbackResponseRate;

    // Module 59 Troubleshooting Correlation
    private long troubleshootingSessionsStarted;
    private long troubleshootingConfirmedResolutions;
    private long troubleshootingEscalations;
    private double troubleshootingDeflectionRate;

    @Builder.Default
    private List<ArticleEffectivenessItemDto> topPerformingArticles = new ArrayList<>();

    @Builder.Default
    private List<ArticleEffectivenessItemDto> attentionRequiredArticles = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ArticleEffectivenessItemDto {
        private String articleId;
        private String title;
        private String category;
        private int viewCount;
        private long feedbackCount;
        private long helpfulCount;
        private double helpfulnessRate;
        private int qualityScore;
        private String primaryDefectSignal;
    }
}


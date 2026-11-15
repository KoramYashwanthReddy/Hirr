package com.hyrrapp.modules.support.selfservice.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfServiceArticleDetailDto {
    private String articleId;
    private String slug;
    private String title;
    private String summary;
    private String content;
    private String articleType;
    private String lifecycleState;
    private String visibilityScope;
    private String scopeType;
    private String scopeId;
    private String primaryCategory;
    private List<String> tags;
    private String supportedFeature;
    private String intendedAudience;
    private String applicableProductVersion;
    private Long contentVersion;
    private String authorName;
    private String reviewerName;
    private LocalDateTime publishedAt;
    private LocalDateTime updatedAt;
    private Instant lastReviewedAt;
    private Instant nextReviewDueAt;
    private boolean reviewOverdue;
    private int estimatedReadTimeMinutes;
    private long helpfulCount;
    private long notHelpfulCount;
    private double helpfulnessPercentage;
    private double relevanceScore;
    private String matchBasis; // DETERMINISTIC_METADATA, FULL_TEXT_RANKED, AI_COPILOT_ASSISTED
    private List<SelfServiceArticleDetailDto> relatedArticles;
}


package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Standardized composite recommendation item representing any recommendation family in HirrApp
 * (Jobs, Candidates, Companies, People, Skills, Hiring Actions, Interview Preparation).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UnifiedRecommendationItemDto {

    private String id;
    private Long targetId;
    private RecommendationCategory category;
    private RankingFamily rankingFamily;
    private ScoreSemantics scoreSemantics;

    private int rank;
    private Double rawScore;
    private Double normalizedScore;
    private Double finalRankScore;

    private String title;
    private String subtitle;
    private String location;
    private String primaryAction;
    private String sourcePlacement;

    private String rankingExplanation;

    @Builder.Default
    private List<String> matchHighlights = new ArrayList<>();

    // Module 25: A/B Testing & Experimentation Context
    private Long experimentId;
    private Long variantId;
    private String variantKey;

    // Preserved underlying payload
    private Object payload;
}

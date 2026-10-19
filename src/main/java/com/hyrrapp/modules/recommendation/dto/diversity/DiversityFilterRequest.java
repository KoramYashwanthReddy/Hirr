package com.hyrrapp.modules.recommendation.dto.diversity;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.*;

/**
 * Request payload for diversity, freshness, and duplicate suppression operations.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DiversityFilterRequest {

    private Long userId;
    private Long companyId;
    private RecommendationCategory category;

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 20;

    @Builder.Default
    private boolean applyRanking = true;

    private DiversityConfigDto overrideConfig;

    @Builder.Default
    private java.util.List<com.hyrrapp.modules.recommendation.dto.ranking.RankableItem<Object>> items = new java.util.ArrayList<>();
}

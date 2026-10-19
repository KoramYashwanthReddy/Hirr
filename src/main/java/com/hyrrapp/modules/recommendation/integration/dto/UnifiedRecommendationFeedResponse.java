package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UnifiedRecommendationFeedResponse {

    @Builder.Default
    private List<UnifiedRecommendationItemDto> items = new ArrayList<>();

    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
    private boolean first;
    private boolean last;

    @Builder.Default
    private Map<RecommendationCategory, Long> categoryCounts = new LinkedHashMap<>();

    private String rankingVersion;
    private Long activeExperimentId;
    private String activeExperimentVariantKey;
}

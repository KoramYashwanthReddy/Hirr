package com.hyrrapp.modules.support.knowledge.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContextualRecommendationResponse {
    private String contextType;
    private int returnedCount;
    private List<SearchResultItemDto> recommendations;
    private String contextualBasis;
}


package com.hyrrapp.modules.recommendation.integration.dto;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UnifiedRecommendationFeedRequest {

    private String query;
    private List<RecommendationCategory> categories;
    private String location;
    private Double minScore;

    @Builder.Default
    private String sortBy = "SCORE";

    @Builder.Default
    private String sortDirection = "DESC";

    @Builder.Default
    private Boolean excludeApplied = true;

    @Builder.Default
    private Boolean excludeDismissed = true;

    @Min(value = 0, message = "Page index must be greater than or equal to 0")
    @Builder.Default
    private int page = 0;

    @Min(value = 1, message = "Page size must be at least 1")
    @Max(value = 100, message = "Page size cannot exceed 100")
    @Builder.Default
    private int size = 20;
}

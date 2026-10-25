package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationDismissalRequest {

    @NotNull(message = "Category is required")
    private RecommendationCategory category;

    @NotNull(message = "Target ID is required")
    private Long targetId;

    private String reason;
    private String trackingId;
}

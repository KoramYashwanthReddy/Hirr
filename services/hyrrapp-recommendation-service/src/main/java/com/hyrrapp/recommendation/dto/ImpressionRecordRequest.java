package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImpressionRecordRequest {

    @NotNull(message = "Category is required")
    private RecommendationCategory category;

    @NotNull(message = "Target ID is required")
    private Long targetId;

    private String trackingId;
    private Integer position;
    private Long dwellTimeMs;
    private String idempotencyKey;
    private String sourcePlacement;
}

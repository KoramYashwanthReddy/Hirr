package com.hyrrapp.modules.recommendation.dto.request;

import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

/**
 * Request DTO for recording recommendation user interactions and engagement events.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ActivityRecordRequest {

    @NotNull(message = "Activity type is required")
    private RecommendationActivityType activityType;

    @NotNull(message = "Recommendation category is required")
    private RecommendationCategory category;

    @NotNull(message = "Target entity ID is required")
    private Long targetId;

    private String trackingId;

    @Min(value = 0, message = "Position must be greater than or equal to 0")
    private Integer position;

    @Min(value = 0, message = "Dwell time must be positive")
    private Long dwellTimeMs;

    private String sourcePlacement;

    private String metadata;

    private String idempotencyKey;
}

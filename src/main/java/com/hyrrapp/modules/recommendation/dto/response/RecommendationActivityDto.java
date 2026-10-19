package com.hyrrapp.modules.recommendation.dto.response;

import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Response DTO representing an authenticated user's recommendation interaction record.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationActivityDto {

    private Long id;
    private Long userId;
    private RecommendationActivityType activityType;
    private RecommendationCategory category;
    private Long targetId;
    private String trackingId;
    private Integer position;
    private Long dwellTimeMs;
    private String sourcePlacement;
    private String metadata;
    private String idempotencyKey;
    private LocalDateTime createdAt;
}

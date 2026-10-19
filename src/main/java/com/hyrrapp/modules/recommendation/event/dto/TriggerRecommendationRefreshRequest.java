package com.hyrrapp.modules.recommendation.event.dto;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.*;

/**
 * Request payload to manually trigger or schedule targeted recommendation refresh.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriggerRecommendationRefreshRequest {

    private Long userId;
    private Long companyId;
    private Long jobId;
    private RecommendationCategory category;

    @Builder.Default
    private boolean forceRebuildProfile = false;

    private String reason;
}

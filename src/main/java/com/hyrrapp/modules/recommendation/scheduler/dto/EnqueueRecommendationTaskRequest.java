package com.hyrrapp.modules.recommendation.scheduler.dto;

import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Request payload for enqueuing a background recommendation task.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnqueueRecommendationTaskRequest {

    private RecommendationTaskType taskType;
    @Builder.Default
    private int priority = 5;
    private Long userId;
    private Long companyId;
    private Long jobId;
    private String referenceId;
    private Map<String, Object> payload;
    private String idempotencyKey;
    private String correlationId;
    @Builder.Default
    private Long sourceDataVersion = 1L;
    @Builder.Default
    private int maxAttempts = 3;
}

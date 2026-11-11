package com.hyrrapp.modules.integration.logs.dto;

import com.hyrrapp.modules.integration.logs.model.ActivityCategory;
import com.hyrrapp.modules.integration.logs.model.ActivityOutcome;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record UnifiedActivityItemDto(
        String activityId,
        ActivityCategory category,
        String eventType,
        String identifier,
        String resourceName,
        ActivityOutcome outcome,
        String status,
        LocalDateTime occurredAt,
        LocalDateTime completedAt,
        Long durationMs,
        Integer attemptCount,
        String summary,
        String eventId
) {
}

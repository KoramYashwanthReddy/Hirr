package com.hyrrapp.modules.recommendation.event.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Audit result capturing the exact outcome of an event-driven recommendation update.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecommendationEventProcessingResult {

    private String eventId;
    private EventType eventType;
    private String status; // PROCESSED, DUPLICATE_SKIPPED, FAILED, IGNORED_UNRELATED
    private Long aggregateId;
    private Long userId;
    private Long companyId;

    @Builder.Default
    private List<RecommendationCategory> affectedCategories = new ArrayList<>();

    @Builder.Default
    private List<String> invalidatedKeyPatterns = new ArrayList<>();

    @Builder.Default
    private List<String> recalculatedEntities = new ArrayList<>();

    private long executionTimeMs;
    private String errorMessage;
    private LocalDateTime timestamp;
}

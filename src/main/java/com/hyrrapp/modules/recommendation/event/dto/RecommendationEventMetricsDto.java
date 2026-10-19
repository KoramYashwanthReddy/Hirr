package com.hyrrapp.modules.recommendation.event.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Operational observability metrics for the event-driven recommendation integration layer.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecommendationEventMetricsDto {

    private long totalEventsReceived;
    private long totalEventsProcessed;
    private long totalDuplicatesIgnored;
    private long totalEventsFailed;
    private double averageProcessingTimeMs;
    private String lastProcessedEventId;
    private String lastProcessedEventType;
    private LocalDateTime lastProcessedAt;

    @Builder.Default
    private Map<String, Long> eventTypeCounts = new HashMap<>();

    @Builder.Default
    private Map<String, Long> categoryInvalidationCounts = new HashMap<>();
}

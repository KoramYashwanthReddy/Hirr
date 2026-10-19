package com.hyrrapp.modules.recommendation.dto.diversity;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

/**
 * Observability telemetry detailing candidate dropoff and suppression decisions.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DeduplicationMetricsDto {

    private int totalCandidatesReceived;
    private int exactDuplicatesRemoved;
    private int nearDuplicatesSuppressed;
    private int staleOrExpiredExcluded;
    private int userDismissedExcluded;
    private int impressionFatiguedPenalized;
    private int attributeCappedExcluded;
    private int finalEligibleCount;
    private long executionTimeMs;
}

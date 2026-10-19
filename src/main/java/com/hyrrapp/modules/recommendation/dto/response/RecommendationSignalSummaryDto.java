package com.hyrrapp.modules.recommendation.dto.response;

import lombok.*;

import java.util.List;
import java.util.Map;

/**
 * Aggregated signal profile summarizing a user's recent recommendation exposure,
 * positive affinities, and negative suppressions.
 * Serves as the validated behavioral contract for Module 08 (Interest Profiling).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationSignalSummaryDto {

    private Long userId;
    private long totalImpressions;
    private long totalActivities;
    private long positiveSignalsCount;
    private long negativeSignalsCount;

    /**
     * Volume of interactions per category (e.g. JOBS -> 15, COMPANIES -> 4).
     */
    private Map<String, Long> categoryActivityCounts;

    /**
     * Recent positive target IDs grouped by category (e.g. JOBS -> [101, 102]).
     */
    private Map<String, List<Long>> recentPositiveTargetIds;

    /**
     * Recent negative/dismissed target IDs grouped by category.
     */
    private Map<String, List<Long>> recentNegativeTargetIds;
}

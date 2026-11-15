package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.JourneyStage;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Aggregated operational metrics, journey conversion rates, and friction indicators for Trusted Job Search (Module 50).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PostLaunchMetricsSummaryDto {

    // ─── 1. Search Metrics ───
    private long totalSearches;
    private long successfulSearches;
    private long failedSearches;
    private long emptyResultSearches;
    private double searchErrorRate;
    private double emptyResultRate;
    private double searchLatencyP50Ms;
    private double searchLatencyP95Ms;
    private double searchLatencyP99Ms;
    private Map<String, Long> filterUsage;

    // ─── 2. Job Detail Metrics ───
    private long totalDetailRequests;
    private long successfulDetailRequests;
    private long missingDetailRequests;
    private long failedDetailRequests;
    private double detailLatencyP50Ms;
    private double detailLatencyP95Ms;
    private double searchToDetailConversionRate;

    // ─── 3. Trust & Verification Metrics ───
    private long verifiedJobsCount;
    private long pendingReviewJobsCount;
    private long unverifiedJobsCount;
    private long rejectedJobsCount;
    private long conflictingSignalsDetected;
    private long missingEvidenceDetected;

    // ─── 4. Matching & Recommendation Metrics ───
    private long totalMatchEvaluations;
    private long successfulMatchEvaluations;
    private long failedMatchEvaluations;
    private double averageMatchScore;
    private Map<String, Long> matchScoreDistribution;

    // ─── 5. Application Journey Metrics ───
    private long submissionAttempts;
    private long successfulSubmissions;
    private long validationFailures;
    private long duplicatePrevented;
    private long timelineRetrievals;
    private double applicationCompletionRate;

    // ─── 6. Funnel & Friction Analysis ───
    private Map<JourneyStage, Long> funnelCounts;
    private Map<String, Double> stageConversions;
    private long repeatedEmptySearchCount;
    private long repeatedValidationFailureCount;
    private List<String> frictionObservations;

    // ─── 7. Operational Metadata ───
    private LocalDateTime generatedAt;
    private String environment;
    private String aggregationWindow;
    private boolean simulatedBaseline;
}


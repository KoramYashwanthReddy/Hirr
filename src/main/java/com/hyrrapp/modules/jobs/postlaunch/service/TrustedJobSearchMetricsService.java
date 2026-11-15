package com.hyrrapp.modules.jobs.postlaunch.service;

import com.hyrrapp.modules.jobs.postlaunch.dto.PostLaunchMetricsSummaryDto;
import com.hyrrapp.modules.jobs.postlaunch.enums.JourneyStage;

import java.util.Map;

/**
 * Service for post-launch metrics aggregation and candidate journey analysis (Module 50).
 */
public interface TrustedJobSearchMetricsService {

    void recordSearch(boolean success, int resultCount, long latencyMs, Map<String, Boolean> filtersUsed);

    void recordJobDetail(boolean success, boolean missing, long latencyMs);

    void recordMatchEvaluation(boolean success, Integer score, long latencyMs);

    void recordApplicationSubmission(boolean success, boolean validationFailed, boolean duplicate);

    void recordTimelineRetrieval();

    void recordJourneyStage(JourneyStage stage);

    PostLaunchMetricsSummaryDto getMetricsSummary(String timeWindow);

    void resetTransientMetrics();
}


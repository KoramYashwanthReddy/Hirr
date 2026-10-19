package com.hyrrapp.modules.recommendation.analytics.dto;

import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Detailed engagement breakdown across clicks, saves, dismissals, applications, and feedback.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EngagementMetricsDto {

    private long totalImpressions;
    private long totalClicks;
    private long totalSaves;
    private long totalDismissals;
    private long totalApplicationsStarted;
    private long totalApplicationsCompleted;
    private long totalFollowActions;

    // Rates (Percentages 0.0 - 100.0)
    private double clickThroughRate;
    private double saveRate;
    private double dismissalRate;
    private double applicationStartRate;
    private double applicationCompletionRate; // completed / clicks
    private double followRate;

    // Explicit Feedback
    private long positiveFeedbackCount;
    private long negativeFeedbackCount;
    private double positiveFeedbackRatio;

    // Segment Breakdown by Category
    private Map<String, Double> categoryCtrMap;
    private Map<String, Double> categoryDismissalRateMap;

    // Dwell Time (ms)
    private double avgDwellTimeMs;

    private SampleStatus sampleStatus;
    private String attributionModelNote;
}

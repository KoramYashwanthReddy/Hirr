package com.hyrrapp.modules.recommendation.analytics.dto;

import com.hyrrapp.modules.recommendation.analytics.model.MetricTimeWindow;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Filter criteria for querying recommendation quality and performance analytics.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationAnalyticsFilterDto {

    @Builder.Default
    private MetricTimeWindow timeWindow = MetricTimeWindow.LAST_7_DAYS;

    private LocalDateTime customStartDate;
    private LocalDateTime customEndDate;

    /**
     * Optional recommendation category filter (null or ALL implies all categories).
     */
    private RecommendationCategory category;

    /**
     * Optional companyId for tenant-isolated company views.
     */
    private Long companyId;

    /**
     * Optional ranking algorithm version filter (e.g., 'v21.0-default').
     */
    private String rankingVersion;

    /**
     * Optional minimum sample size threshold (defaults to 10 if not specified).
     */
    @Builder.Default
    private int minSampleSize = 10;
}

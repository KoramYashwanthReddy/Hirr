package com.hyrrapp.modules.support.analytics.forecasting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemandForecastRequest {

    private Instant startDate;
    private Instant endDate;

    @Builder.Default
    private int horizonDays = 14;

    @Builder.Default
    private String interval = "DAILY"; // DAILY, WEEKLY

    @Builder.Default
    private String dimension = "OVERALL"; // OVERALL, CATEGORY, PRIORITY, QUEUE

    @Builder.Default
    private String method = "MOVING_AVERAGE"; // MOVING_AVERAGE, WEIGHTED_MOVING_AVERAGE, SEASONAL_NAIVE, FALLBACK_BASELINE

    private String companyId;

    @Builder.Default
    private int windowDays = 7;
}


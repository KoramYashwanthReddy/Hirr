package com.hyrrapp.modules.integration.analytics.dto;

import com.hyrrapp.modules.integration.analytics.model.AnalyticsTimeInterval;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record TimeseriesAnalyticsResponse(
        LocalDateTime from,
        LocalDateTime to,
        AnalyticsTimeInterval interval,
        String timezone,
        List<TimeseriesDataPointDto> dataPoints
) {
}

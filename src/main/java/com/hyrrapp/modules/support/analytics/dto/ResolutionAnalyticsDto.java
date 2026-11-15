package com.hyrrapp.modules.support.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionAnalyticsDto {
    private long totalResolvedCount;
    private Double avgDurationMinutes;
    private Double medianDurationMinutes;
    private Long minDurationMinutes;
    private Long maxDurationMinutes;
    private Map<String, Long> durationDistribution; // e.g. "< 1h", "1-4h", "4-24h", "1-3d", "> 3d"
    private long reopenedTicketCount;
    private Double reopenRatePercent;
    private long excludedMissingTimestampCount;
}


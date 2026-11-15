package com.hyrrapp.modules.support.analytics.intelligence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionIntelligenceDto {
    private long initialResolutionCount;
    private long finalResolutionCount;
    private Double avgDurationMinutes;
    private Double medianDurationMinutes;
    private Map<String, Long> durationDistribution;
    private long totalReopeningEvents;
    private long uniqueReopenedTickets;
    private Double reopeningRatePercent;
    private long verifiedResolutionCount;
    private long failedVerificationCount;
    private long sampleSize;
    private String dataCompleteness;
}


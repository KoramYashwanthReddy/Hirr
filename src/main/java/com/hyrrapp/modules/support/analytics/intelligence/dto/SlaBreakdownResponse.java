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
public class SlaBreakdownResponse {
    private Map<String, SlaMetricBreakdownItemDto> byPriority;
    private Map<String, SlaMetricBreakdownItemDto> byCategory;
    private Map<String, SlaMetricBreakdownItemDto> byQueue;
    private Map<String, SlaMetricBreakdownItemDto> byCompany;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SlaMetricBreakdownItemDto {
        private long eligibleCount;
        private long compliantCount;
        private long breachedCount;
        private Double complianceRatePercent;
    }
}


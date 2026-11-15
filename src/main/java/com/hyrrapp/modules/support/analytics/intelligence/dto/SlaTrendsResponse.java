package com.hyrrapp.modules.support.analytics.intelligence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaTrendsResponse {
    private String interval;
    private List<SlaTrendPointDto> datapoints;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SlaTrendPointDto {
        private String bucketLabel;
        private String timestamp;
        private long eligibleCount;
        private long compliantCount;
        private long breachedCount;
        private Double complianceRatePercent;
    }
}


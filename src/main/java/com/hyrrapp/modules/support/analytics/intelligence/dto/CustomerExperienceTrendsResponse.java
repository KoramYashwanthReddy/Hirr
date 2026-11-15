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
public class CustomerExperienceTrendsResponse {
    private String interval;
    private List<CustomerExperienceTrendPointDto> trends;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomerExperienceTrendPointDto {
        private String bucketLabel;
        private String timestamp;
        private long responseCount;
        private Double avgCsat;
        private Double positiveRatePercent;
        private Double repeatContactRatePercent;
    }
}


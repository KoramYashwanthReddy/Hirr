package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DependencyFailureAnalyticsResponse {

    private long totalBlockedEvaluations;
    private Map<String, Long> reasonBreakdown;
    private List<FailingDependencyItem> frequentFailures;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FailingDependencyItem {
        private String featureKey;
        private String reasonCode;
        private long failureCount;
        private String sampleReason;
    }
}

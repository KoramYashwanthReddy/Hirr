package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureAuditStatsResponse {

    private long totalEvents;
    private long successCount;
    private long failureCount;
    private long securityEventsCount;
    private long configurationChangesCount;
    private long verifiedRecordsCount;
    private String integrityStatus;
    private Instant lastVerifiedAt;
    private Long lastVerifiedSequence;
    private List<TopChangedFeatureMetric> topChangedFeatures;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopChangedFeatureMetric {
        private String featureKey;
        private long changeCount;
    }
}

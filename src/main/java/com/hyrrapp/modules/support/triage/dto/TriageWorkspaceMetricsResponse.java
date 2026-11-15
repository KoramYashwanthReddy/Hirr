package com.hyrrapp.modules.support.triage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriageWorkspaceMetricsResponse {
    private long totalClassifications;
    private long pendingClassificationReviews;
    private long acceptedClassifications;
    private long correctedClassifications;
    private long totalDuplicateMatchesDetected;
    private long confirmedDuplicatesCount;
    private long dismissedDuplicatesCount;
    private long totalRoutingRecommendations;
    private long acceptedRoutingCount;
    private Map<String, Long> classificationByStatus;
    private Map<String, Long> duplicateByStatus;
    private Map<String, Long> routingByStatus;
}


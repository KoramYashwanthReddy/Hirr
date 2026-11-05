package com.hyrrapp.notification.featureflag;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Module 43: Feature Flag Evaluation Result DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureFlagEvaluationResult {

    private boolean enabled;
    private String flagKey;
    private String reason;
    private Long tenantId;
    private Long flagVersion;
    private LocalDateTime evaluationTimestamp;
}


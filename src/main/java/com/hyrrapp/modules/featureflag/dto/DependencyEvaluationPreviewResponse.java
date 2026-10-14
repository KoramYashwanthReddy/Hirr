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
public class DependencyEvaluationPreviewResponse {

    private String featureKey;
    private String featureName;
    private boolean eligible;
    private EvaluationReasonCode reasonCode;
    private String reason;
    private List<RequiredDependencyStatus> requiredDependencies;
    private Instant evaluatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RequiredDependencyStatus {
        private Long featureId;
        private String featureKey;
        private String featureName;
        private boolean eligible;
        private EvaluationReasonCode reasonCode;
        private String reason;
    }
}

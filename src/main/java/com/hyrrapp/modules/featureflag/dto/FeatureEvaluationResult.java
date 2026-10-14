package com.hyrrapp.modules.featureflag.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeatureEvaluationResult {

    private String featureKey;
    private boolean enabled;
    private EvaluationReasonCode reasonCode;
    private String reason;
    private String environmentKey;
    private LocalDateTime evaluatedAt;

    // Optional diagnostic details (only for authorized super admin diagnostic inspection)
    private Long matchedRuleId;
    private String matchedRuleName;
    private Integer rolloutBucket;
    private Integer rolloutPercentage;
    private String rolloutName;
    private Map<String, Object> diagnosticDetails;

    public static FeatureEvaluationResult disabled(
            String featureKey,
            String environmentKey,
            EvaluationReasonCode reasonCode,
            String reason
    ) {
        return FeatureEvaluationResult.builder()
                .featureKey(featureKey)
                .environmentKey(environmentKey)
                .enabled(false)
                .reasonCode(reasonCode)
                .reason(reason)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    public static FeatureEvaluationResult enabled(
            String featureKey,
            String environmentKey,
            String reason
    ) {
        return FeatureEvaluationResult.builder()
                .featureKey(featureKey)
                .environmentKey(environmentKey)
                .enabled(true)
                .reasonCode(EvaluationReasonCode.FEATURE_ENABLED)
                .reason(reason)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    public static FeatureEvaluationResult enabled(
            String featureKey,
            String environmentKey,
            EvaluationReasonCode reasonCode,
            String reason
    ) {
        return FeatureEvaluationResult.builder()
                .featureKey(featureKey)
                .environmentKey(environmentKey)
                .enabled(true)
                .reasonCode(reasonCode != null ? reasonCode : EvaluationReasonCode.FEATURE_ENABLED)
                .reason(reason)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }
}

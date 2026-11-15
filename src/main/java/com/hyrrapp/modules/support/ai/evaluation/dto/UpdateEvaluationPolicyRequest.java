package com.hyrrapp.modules.support.ai.evaluation.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEvaluationPolicyRequest {
    private String policyName;
    private Double minAcceptanceScore;
    private Double reviewThresholdScore;
    private Boolean requireEvidenceCheck;
    private Boolean requireStructuralCheck;
    private Boolean requireHumanReview;
    private String fallbackStrategy;
}


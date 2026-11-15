package com.hyrrapp.modules.support.ai.evaluation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEvaluationPolicyRequest {

    @NotBlank(message = "policyName is required")
    private String policyName;

    @NotBlank(message = "operationType is required")
    private String operationType;

    private String companyId;

    @NotNull(message = "minAcceptanceScore is required")
    private Double minAcceptanceScore;

    @NotNull(message = "reviewThresholdScore is required")
    private Double reviewThresholdScore;

    @Builder.Default
    private Boolean requireEvidenceCheck = true;

    @Builder.Default
    private Boolean requireStructuralCheck = true;

    @Builder.Default
    private Boolean requireHumanReview = false;

    @NotBlank(message = "fallbackStrategy is required")
    private String fallbackStrategy; // MANUAL_WORKFLOW, DETERMINISTIC_PROCESSING, HUMAN_REVIEW, PARTIAL_RESULT, REJECT
}


package com.hyrrapp.modules.support.ai.evaluation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiEvaluationPolicyDto {
    private String policyId;
    private String policyName;
    private String operationType;
    private String companyId;
    private Double minAcceptanceScore;
    private Double reviewThresholdScore;
    private boolean requireEvidenceCheck;
    private boolean requireStructuralCheck;
    private boolean requireHumanReview;
    private String fallbackStrategy;
    private Integer policyVersion;
    private String status;
    private String createdBy;
    private String approvedBy;
    private LocalDateTime activatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}


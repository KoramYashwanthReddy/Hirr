package com.hyrrapp.modules.support.ai.evaluation.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiEvaluationResponse {
    private String evaluationId;
    private String requestId;
    private String ticketReference;
    private String operationType;
    private String policyId;
    private Integer policyVersion;
    private Double providerConfidence;
    private Double relevanceScore;
    private Double evidenceCoverage;
    private String structuralValidity; // PASSED, WARNING, FAILED
    private String evidenceValidity; // PASSED, WARNING, FAILED, NOT_APPLICABLE
    private String operationCheckValidity; // PASSED, WARNING, FAILED
    private String disposition; // ACCEPTED, ACCEPTED_WITH_WARNINGS, REQUIRES_REVIEW, REJECTED, FALLBACK_APPLIED, PROCESSING_FAILED
    private boolean requiresHumanReview;
    private boolean fallbackApplied;
    private String fallbackStrategy;
    private String fallbackReason;
    private List<String> validationWarnings;
    private String evaluatedContent;
    private String reviewId;
    private LocalDateTime createdAt;
}


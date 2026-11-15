package com.hyrrapp.modules.support.ai.evaluation.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiReviewRequestDto {
    private String reviewId;
    private String evaluationId;
    private String ticketReference;
    private String operationType;
    private String companyId;
    private String policyId;
    private Integer policyVersion;
    private String reviewReason;
    private String priority;
    private Double confidenceScore;
    private String proposedOutput;
    private List<String> validationWarnings;
    private String supportingEvidence;
    private String status;
    private String assignedReviewerId;
    private String assignedReviewerName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}


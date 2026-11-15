package com.hyrrapp.modules.support.ai.evaluation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiReviewDecisionDto {
    private String decisionId;
    private String reviewId;
    private String reviewerId;
    private String reviewerName;
    private String reviewerRole;
    private String decision;
    private String feedbackCode;
    private String decisionReason;
    private String editedContent;
    private Integer policyVersionApplied;
    private LocalDateTime createdAt;
}


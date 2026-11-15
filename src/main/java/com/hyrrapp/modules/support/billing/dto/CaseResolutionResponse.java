package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaseResolutionResponse {

    private Long id;
    private String verificationReference;
    private Long billingCaseId;
    private String caseReference;
    private String caseCategory;
    private String resolutionSummary;
    private String resolutionCategory;
    private String submittedById;
    private String submittedByName;
    private LocalDateTime submittedAt;
    private String verifyingActorId;
    private String verifyingActorName;
    private LocalDateTime verifiedAt;
    private String verificationStatus;
    private String verificationOutcome;
    private String failureReason;
    private Long relatedTransactionId;
    private Long relatedRefundId;
    private Long relatedDisputeId;
    private Long relatedSubscriptionId;
    private Long relatedReconciliationId;
    private Integer attemptNumber;
    private List<VerificationCheckDto> checks;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

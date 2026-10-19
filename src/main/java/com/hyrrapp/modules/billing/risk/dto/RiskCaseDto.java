package com.hyrrapp.modules.billing.risk.dto;

import com.hyrrapp.modules.billing.risk.*;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskCaseDto {

    private String caseId;
    private String assessmentId;
    private RiskSubjectType subjectType;
    private String subjectId;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private RiskCategory severity;
    private RiskCaseStatus status;
    private String assignedReviewer;
    private String reviewReason;
    private String reviewerNotes;
    private RiskCaseResolution resolution;
    private String resolutionReason;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

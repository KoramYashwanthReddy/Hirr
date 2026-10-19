package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationCaseReportItemDto {

    private Long caseId;
    private String caseNumber;
    private Long companyId;
    private String companyName;
    private String companyDomain;
    private String ownerEmail;
    private String assignedReviewerEmail;
    private String status;
    private String currentStage;
    private String priority;
    private LocalDateTime submittedAt;
    private LocalDateTime lastReviewedAt;
    private LocalDateTime finalDecisionAt;
    private Double turnaroundHours;
}

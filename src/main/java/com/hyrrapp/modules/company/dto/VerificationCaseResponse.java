package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationCaseResponse {

    private Long id;
    private String caseNumber;
    private Long companyId;
    private String companyName;
    private String legalName;
    private String website;
    private String domain;
    private String country;
    private Long ownerUserId;
    private String ownerName;
    private String ownerEmail;
    private String ownerPhone;
    private VerificationCaseStatus status;
    private VerificationStageType currentStage;
    private String priority;
    private String notes;
    private String rejectionReason;
    private LocalDateTime submittedAt;
    private LocalDateTime lastReviewedAt;
    private LocalDateTime completedAt;
    private Long assignedReviewerId;
    private String assignedReviewerEmail;
    private String assignedReviewerName;
    private List<VerificationStageResponse> stages;
    private List<VerificationDocumentResponse> documents;
    private List<VerificationAuditEventResponse> auditEvents;
    private List<VerificationSignalResponse> signals;
    private List<VerificationChangeRequestResponse> changeRequests;
}

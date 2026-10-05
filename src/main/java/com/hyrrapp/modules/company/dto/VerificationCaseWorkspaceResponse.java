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
public class VerificationCaseWorkspaceResponse {
    private Long caseId;
    private String caseNumber;
    private Long companyId;
    private String companyName;
    private VerificationCaseStatus status;
    private String statusFormatted;
    private VerificationStageType currentStage;
    private Integer progressPercentage;
    private String priority;
    private Integer riskScore;
    private String riskLevel;
    private LocalDateTime submittedAt;
    private LocalDateTime lastReviewedAt;
    private List<VerificationStageResponse> stages;
    private List<VerificationDocumentResponse> documents;
    private List<VerificationChangeRequestResponse> activeChangeRequests;
    private List<VerificationAuditEventResponse> timeline;
}

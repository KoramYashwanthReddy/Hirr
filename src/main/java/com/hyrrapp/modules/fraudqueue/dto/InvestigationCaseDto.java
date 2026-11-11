package com.hyrrapp.modules.fraudqueue.dto;

import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.model.SubjectType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestigationCaseDto {
    private Long id;
    private String caseReference;
    private Long companyId;
    private SubjectType subjectType;
    private String subjectId;
    private Long referralId;
    private Long campaignId;
    private CasePriority priority;
    private CaseStatus status;
    private Long assignedToUserId;
    private LocalDateTime assignedAt;
    private String investigationObjective;
    private Integer riskScore;
    private String riskCategory;
    private String primarySignalType;
    private String resolutionDecision;
    private LocalDateTime resolvedAt;
    private Long resolvedByUserId;
    private Integer caseVersion;
    private int alertCount;
    private int noteCount;
    private int enforcementCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}


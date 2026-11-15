package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiagnosticCaseDto {

    private Long id;
    private String caseId;
    private String caseReference;
    private String ticketReference;
    private String title;
    private String description;
    private String companyId;
    private String category;
    private String severity;
    private String priority;
    private String status;
    private String assignedEngineerId;
    private String assignedEngineerName;
    private String owningTeamId;
    private String owningTeamName;
    private String environment;
    private String affectedFeature;
    private String reproductionStatus;
    private LocalDateTime dueAt;
    private String resolutionSummary;
    private String resolutionCauseType;
    private String resolutionNotes;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
    private String reopenedBy;
    private LocalDateTime reopenedAt;
    private String reopenReason;
    private Integer reopenCount;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;
    private Long noteCount;
    private Long evidenceCount;
    private Long relatedCaseCount;
}


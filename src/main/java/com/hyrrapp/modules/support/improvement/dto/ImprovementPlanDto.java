package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImprovementPlanDto {
    private String planId;
    private String companyId;
    private String title;
    private String description;
    private String planType;
    private String businessJustification;
    private String targetType;
    private Long targetAgentId;
    private String targetTeamId;
    private String priority;
    private String status;
    private Long planOwnerId;
    private Long responsibleManagerId;
    private LocalDate plannedStartDate;
    private LocalDate targetCompletionDate;
    private LocalDate actualCompletionDate;
    private String completionSummary;
    private String overallOutcome;
    private Integer version;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<ImprovementObjectiveDto> objectives;
    private List<ImprovementActionDto> actions;
    private List<EvidenceReferenceDto> evidenceReferences;
    private List<FollowUpAssessmentDto> assessments;
}


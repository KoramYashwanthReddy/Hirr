package com.hyrrapp.modules.support.technical.reproduction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EngineeringHandoffDto {
    private String handoffId;
    private String caseId;
    private String reportId;
    private String title;
    private String problemSummary;
    private String userBusinessImpact;
    private String observedBehavior;
    private String expectedBehavior;
    private String reproductionStatus;
    private String reproductionInstructions;
    private String appVersion;
    private String environment;
    private String suspectedComponent;
    private String severity;
    private String priority;
    private String targetEngineeringTeam;
    private String targetAssigneeId;
    private String targetAssigneeName;
    private String creatorId;
    private String creatorName;
    private String status;
    private Integer readinessScore;
    private String readinessBlockers;
    private String resolutionReference;
    private String engineeringResponseNotes;
    private String rejectionReason;
    private LocalDateTime submittedAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;

    @Builder.Default
    private List<HandoffClarificationDto> clarifications = new ArrayList<>();

    @Builder.Default
    private List<EvidenceDetailDto> evidenceList = new ArrayList<>();
}


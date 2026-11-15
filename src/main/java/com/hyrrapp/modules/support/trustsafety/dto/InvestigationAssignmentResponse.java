package com.hyrrapp.modules.support.trustsafety.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvestigationAssignmentResponse {

    private Long id;
    private Long investigationId;
    private String investigationReference;
    private String previousInvestigatorId;
    private String previousInvestigatorName;
    private String newInvestigatorId;
    private String newInvestigatorName;
    private String previousTeamId;
    private String newTeamId;
    private String assignedById;
    private String assignedByName;
    private String assignmentReason;
    private Boolean conflictFlagged;
    private Boolean conflictOverride;
    private LocalDateTime createdAt;
}


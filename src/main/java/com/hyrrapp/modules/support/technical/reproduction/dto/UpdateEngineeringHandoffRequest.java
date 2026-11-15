package com.hyrrapp.modules.support.technical.reproduction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEngineeringHandoffRequest {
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
}


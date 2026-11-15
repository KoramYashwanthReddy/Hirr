package com.hyrrapp.modules.support.technical.reproduction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEngineeringHandoffRequest {

    @NotBlank(message = "caseId is required")
    private String caseId;

    private String reportId;

    @NotBlank(message = "title is required")
    @Size(max = 255)
    private String title;

    @NotBlank(message = "problemSummary is required")
    private String problemSummary;

    @NotBlank(message = "userBusinessImpact is required")
    private String userBusinessImpact;

    @NotBlank(message = "observedBehavior is required")
    private String observedBehavior;

    @NotBlank(message = "expectedBehavior is required")
    private String expectedBehavior;

    @Builder.Default
    private String reproductionStatus = "NOT_ATTEMPTED";

    private String reproductionInstructions;

    private String appVersion;

    @Builder.Default
    private String environment = "PRODUCTION";

    private String suspectedComponent;

    @Builder.Default
    private String severity = "MEDIUM";

    @Builder.Default
    private String priority = "P3";

    @NotBlank(message = "targetEngineeringTeam is required")
    private String targetEngineeringTeam;

    private String targetAssigneeId;

    private String targetAssigneeName;
}


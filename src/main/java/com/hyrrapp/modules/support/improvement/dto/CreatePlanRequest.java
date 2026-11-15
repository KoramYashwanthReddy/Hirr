package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePlanRequest {

    private String companyId;

    @NotBlank(message = "title is required")
    private String title;

    private String description;

    @NotBlank(message = "planType is required")
    private String planType; // INDIVIDUAL_AGENT_IMPROVEMENT, TEAM_PERFORMANCE_IMPROVEMENT, etc.

    private String businessJustification;

    @NotBlank(message = "targetType is required")
    private String targetType; // AGENT, TEAM, PROCESS

    private Long targetAgentId;

    private String targetTeamId;

    private String priority; // LOW, MEDIUM, HIGH, URGENT

    private Long responsibleManagerId;

    private LocalDate plannedStartDate;

    private LocalDate targetCompletionDate;
}


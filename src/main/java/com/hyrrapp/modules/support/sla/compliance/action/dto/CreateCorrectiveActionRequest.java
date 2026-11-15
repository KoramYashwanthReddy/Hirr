package com.hyrrapp.modules.support.sla.compliance.action.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCorrectiveActionRequest {

    @NotBlank(message = "Investigation ID is required")
    private String investigationId;

    @NotBlank(message = "Action title is required")
    private String title;

    private String description;

    @NotNull(message = "Category is required")
    private CorrectiveActionCategory category;

    @NotNull(message = "Priority is required")
    private CorrectiveActionPriority priority;

    @NotNull(message = "Owner user ID is required")
    private Long ownerUserId;

    private String ownerName;
    private String supportingTeamId;
    private String supportingTeamName;

    @NotNull(message = "Due date is required")
    private Instant dueDate;
}


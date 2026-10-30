package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReassignTaskRequest {

    @NotNull(message = "New assignee ID is required")
    private Long newAssigneeId;

    private String newAssigneeRole;

    private LocalDateTime newDueAt;

    private String notes;
}


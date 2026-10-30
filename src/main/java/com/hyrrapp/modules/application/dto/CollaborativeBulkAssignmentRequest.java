package com.hyrrapp.modules.application.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CollaborativeBulkAssignmentRequest {

    @NotEmpty(message = "At least one application ID must be provided")
    private List<Long> applicationIds;

    @NotNull(message = "Assignee user ID is required")
    private Long assigneeUserId;

    @Builder.Default
    private String assigneeRole = "RECRUITER"; // RECRUITER or HIRING_MANAGER

    private String notes;
}


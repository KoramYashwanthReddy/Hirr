package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateDepartmentParticipationRequest {

    @NotBlank(message = "Status is required")
    private String status; // REQUESTED, ACKNOWLEDGED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED

    private String assignedResponsibilities;
    private String requestedContribution;
    private String coordinatorId;
    private String coordinatorName;
    private String coordinatorEmail;
    private String internalNotes;
}


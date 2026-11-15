package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestDepartmentParticipationRequest {

    @NotBlank(message = "Department name is required")
    private String departmentName;

    private String departmentId;

    @NotBlank(message = "Assigned responsibilities are required")
    private String assignedResponsibilities;

    private String requestedContribution;
    private String coordinatorId;
    private String coordinatorName;
    private String coordinatorEmail;
    private String internalNotes;
}


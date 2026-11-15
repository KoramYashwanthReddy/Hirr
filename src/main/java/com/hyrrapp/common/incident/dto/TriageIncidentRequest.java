package com.hyrrapp.common.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriageIncidentRequest {

    private String severity;

    private String confidenceLevel;

    private String assignedOwner;

    private String incidentResponseTeam;

    @NotBlank(message = "Triage justification is required")
    private String justification;

    private Boolean markFalsePositive;
}


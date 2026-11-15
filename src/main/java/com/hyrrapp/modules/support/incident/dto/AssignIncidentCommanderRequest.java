package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignIncidentCommanderRequest {

    @NotBlank(message = "Commander ID is required")
    private String commanderId;

    @NotBlank(message = "Commander name is required")
    private String commanderName;

    private String commanderEmail;

    @Builder.Default
    private String role = "INCIDENT_COMMANDER";

    private String assignmentReason;

    private Long expectedVersion;
}


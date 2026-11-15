package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateMajorIncidentRequest {

    @NotBlank(message = "Incident title is required")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @Size(max = 1000, message = "Summary must not exceed 1000 characters")
    private String summary;

    @NotBlank(message = "Detailed description is required")
    private String description;

    @Builder.Default
    private String category = "SERVICE_OUTAGE";

    @Builder.Default
    private String severity = "SEV2";

    @Builder.Default
    private String priority = "P2_HIGH";

    @NotBlank(message = "Severity justification is required when declaring an incident")
    private String severityJustification;

    private String incidentCommanderId;
    private String incidentCommanderName;
    private String incidentCommanderEmail;

    private String originatingCaseId;
    private String originatingCaseReference;
    private String affectedService;
}


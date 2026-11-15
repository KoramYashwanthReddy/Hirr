package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveEscalationRequest {

    @NotBlank(message = "Resolution summary is required")
    private String resolutionSummary;

    private String rootCauseSummary;

    private String preventiveActionNotes;
}


package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttachImpactEvidenceRequest {

    @NotBlank(message = "Evidence type is required")
    private String evidenceType; // SUPPORT_TICKET, TIMELINE_EVENT, DIAGNOSTIC_LOG, METRIC_ALERT, COMMUNICATION_RECORD

    @NotBlank(message = "Evidence reference is required")
    private String evidenceReference;

    @NotBlank(message = "Description is required")
    private String description;
}


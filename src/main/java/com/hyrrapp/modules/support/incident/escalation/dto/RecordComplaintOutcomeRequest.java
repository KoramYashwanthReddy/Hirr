package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordComplaintOutcomeRequest {

    @NotBlank(message = "Outcome type is required")
    private String outcomeType;

    @NotBlank(message = "Outcome summary is required")
    private String outcomeSummary;

    private String resolutionSummary;
}


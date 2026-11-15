package com.hyrrapp.modules.support.technical.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveDiagnosticCaseRequest {

    @NotBlank(message = "Resolution summary is required")
    private String resolutionSummary;

    @NotBlank(message = "Resolution cause type is required")
    private String resolutionCauseType; // CONFIRMED_DEFECT, SUSPECTED_CAUSE, WORKAROUND_APPLIED, CONFIGURATION_CORRECTION, USER_GUIDANCE, UNABLE_TO_REPRODUCE, THIRD_PARTY_ISSUE, NOT_A_DEFECT

    @NotBlank(message = "Resolution notes are required")
    private String resolutionNotes;
}


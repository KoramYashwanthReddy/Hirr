package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordVerificationExecutionRequest {

    private String environment;

    private String targetVersion;

    @NotBlank(message = "Outcome is required (e.g. PASSED, FAILED, BLOCKED, INCONCLUSIVE, NOT_APPLICABLE)")
    private String outcome;

    @NotBlank(message = "Actual result is required")
    private String actualResult;

    private String notes;

    private String blockerDetails;

    private String justification;

    private String evidenceReferences;
}


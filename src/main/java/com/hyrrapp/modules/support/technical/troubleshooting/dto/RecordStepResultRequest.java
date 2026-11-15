package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordStepResultRequest {

    @NotBlank(message = "Step ID is required")
    private String stepId;

    @NotBlank(message = "Outcome is required (PASS, FAIL, NOT_APPLICABLE, INCONCLUSIVE, BLOCKED)")
    private String outcome;

    private String engineerNotes;
}


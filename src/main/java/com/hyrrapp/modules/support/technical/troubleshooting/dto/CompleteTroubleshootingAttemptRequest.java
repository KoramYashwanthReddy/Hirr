package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteTroubleshootingAttemptRequest {

    @NotBlank(message = "Final outcome is required")
    private String finalOutcome;

    private String outcomeNotes;
}


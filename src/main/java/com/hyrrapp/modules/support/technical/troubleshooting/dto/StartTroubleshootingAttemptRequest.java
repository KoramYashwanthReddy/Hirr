package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StartTroubleshootingAttemptRequest {

    @NotBlank(message = "Case ID is required")
    private String caseId;

    @NotBlank(message = "Playbook ID is required")
    private String playbookId;
}


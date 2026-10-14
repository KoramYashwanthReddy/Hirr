package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReopenWorkflowRequest {
    @NotBlank(message = "Reopen reason is mandatory")
    private String reason;

    private String stageKey; // Specific stage to reset or null to reopen entire case
}

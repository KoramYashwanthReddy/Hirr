package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CloseEscalationRequest {

    @NotBlank(message = "Closure summary is required")
    private String closureSummary;
}


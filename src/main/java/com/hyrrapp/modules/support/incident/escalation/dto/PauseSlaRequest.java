package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PauseSlaRequest {

    private boolean paused;

    @NotBlank(message = "Reason for pausing or resuming SLA is required")
    private String reason;
}


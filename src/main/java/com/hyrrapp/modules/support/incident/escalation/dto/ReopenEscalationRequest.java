package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReopenEscalationRequest {

    @NotBlank(message = "Reopen reason is required")
    private String reopenReason;
}


package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcceptRejectEscalationRequest {

    @NotBlank(message = "Action is required (ACCEPT or REJECT)")
    private String action;

    @NotBlank(message = "Rationale or reason is required")
    private String reason;

    private String initialOwnerId;

    private String initialOwnerName;

    private String initialOwnerEmail;
}


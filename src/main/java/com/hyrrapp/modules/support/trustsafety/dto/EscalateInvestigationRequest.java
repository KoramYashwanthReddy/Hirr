package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EscalateInvestigationRequest {

    @NotBlank(message = "Escalation reason is required")
    private String escalationReason;

    private String targetRole; // e.g., ROLE_TRUST_SAFETY_LEAD, ROLE_SUPPORT_MANAGER, ROLE_LEGAL
}


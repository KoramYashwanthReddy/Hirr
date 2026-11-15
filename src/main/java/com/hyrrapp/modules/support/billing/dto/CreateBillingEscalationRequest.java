package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBillingEscalationRequest {

    @NotBlank(message = "Escalation type is required")
    private String escalationType;

    @NotBlank(message = "Target team is required")
    private String targetTeam;

    @NotBlank(message = "Reason is required")
    private String reason;

    private String blockerDetails;

    private String evidenceReferences;
}


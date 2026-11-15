package com.hyrrapp.modules.support.sla.compliance.action.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionVerificationRequest {

    @NotNull(message = "Verification decision is required")
    private VerificationDecision decision;

    private String notes;
}


package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Diagnostic request payload for live referral API error simulations (Module 04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralErrorSimulationRequest {

    @NotBlank(message = "Error type is required for simulation")
    @Pattern(
            regexp = "^(VALIDATION_ERROR|NOT_FOUND|CONFLICT|DOMAIN_VIOLATION|ACCESS_DENIED|RATE_LIMIT|INTERNAL_ERROR)$",
            message = "Error type must be one of: VALIDATION_ERROR, NOT_FOUND, CONFLICT, DOMAIN_VIOLATION, ACCESS_DENIED, RATE_LIMIT, INTERNAL_ERROR"
    )
    private String errorType;

    private String customMessage;

    private String targetField;
}


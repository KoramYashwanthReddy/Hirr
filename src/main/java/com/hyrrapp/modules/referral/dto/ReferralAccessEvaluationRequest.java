package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for evaluating a referral permission and boundary check (Module 05).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAccessEvaluationRequest {

    @NotBlank(message = "Permission identifier is required")
    private String permission;

    private Long companyId;

    private Long resourceOwnerUserId;

    private String simulatedRole;

    private Boolean simulatedActiveMembership;
}


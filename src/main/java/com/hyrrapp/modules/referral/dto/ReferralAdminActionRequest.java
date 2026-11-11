package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for executing an audited referral lifecycle status transition,
 * administrative review, or authorized administrative correction (Module 07).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAdminActionRequest {

    @NotNull(message = "companyId is required")
    private Long companyId;

    @NotBlank(message = "actionType is required (e.g. STATUS_TRANSITION, ADMIN_REVIEW, ADMIN_CORRECTION, WITHDRAWAL)")
    private String actionType;

    private String targetStatus;

    private String targetEligibilityStatus;

    private String disqualificationReason;

    private String adminReason;

    private String idempotencyKey;

    @Builder.Default
    private String sourceChannel = "ADMIN_CONSOLE";
}


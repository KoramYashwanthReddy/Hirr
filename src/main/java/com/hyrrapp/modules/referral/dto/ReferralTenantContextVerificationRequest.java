package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload to verify server-side tenant membership and context establishment (Module 06).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralTenantContextVerificationRequest {

    @NotNull(message = "requestedCompanyId is required")
    private Long requestedCompanyId;

    @Builder.Default
    private String requestSource = "HEADER_X_COMPANY_ID";
}


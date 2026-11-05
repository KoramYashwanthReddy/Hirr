package com.hyrrapp.modules.billing.policy.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Request payload for creating or updating a company policy override.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyPolicyOverrideRequest {

    @NotBlank(message = "Feature key is required")
    private String featureKey;

    @NotNull(message = "Policy category is required")
    @Builder.Default
    private PolicyCategory policyCategory = PolicyCategory.COMPANY_POLICY;

    /**
     * Whether the company permits or disables this feature.
     * Note: Setting true for a feature not entitled by the company's plan is strictly rejected.
     */
    @NotNull(message = "Enabled flag is required")
    private Boolean enabled;

    /**
     * Optional JSON configuration (e.g. quiet hours, interview buffer rules, candidate communication filters).
     */
    private String configJson;

    /**
     * Optional effective start timestamp (defaults to now).
     */
    private LocalDateTime effectiveFrom;

    /**
     * Optional effective end timestamp (null for indefinite).
     */
    private LocalDateTime effectiveUntil;

    /**
     * Reason for creating or modifying the override.
     */
    private String reason;
}


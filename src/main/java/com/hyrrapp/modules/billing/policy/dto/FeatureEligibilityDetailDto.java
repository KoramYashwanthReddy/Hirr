package com.hyrrapp.modules.billing.policy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

/**
 * Breakdown of feature entitlement and company-level eligibility.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeatureEligibilityDetailDto {

    /**
     * Canonical recruitment feature identifier.
     */
    private String featureKey;

    /**
     * Feature name.
     */
    private String featureName;

    /**
     * Whether the active subscription plan grants this feature.
     */
    private boolean entitledInPlan;

    /**
     * Whether the company has explicitly enabled/disabled this feature via override.
     */
    private boolean enabledByCompany;

    /**
     * Final effective decision: entitledInPlan && enabledByCompany.
     */
    private boolean effectiveAllowed;

    /**
     * Reason code explaining status (e.g. ENTITLED_AND_ACTIVE, DISABLED_BY_COMPANY_POLICY, NOT_IN_PLAN, SUBSCRIPTION_EXPIRED).
     */
    private String statusReason;

    /**
     * Optional numeric quota limit (if metered).
     */
    private Long numericLimit;

    /**
     * Whether quota is unlimited.
     */
    private Boolean isUnlimited;
}


package com.hyrrapp.modules.billing.policy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete summary of a company's effective subscription feature eligibility,
 * notification eligibility, recommendation eligibility, and active company overrides (Module 30).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyEligibilitySummaryDto {

    private Long companyId;
    private String planCode;
    private String planName;
    private String subscriptionStatus;
    private boolean isSubscriptionActive;

    @Builder.Default
    private Map<String, FeatureEligibilityDetailDto> features = new LinkedHashMap<>();

    @Builder.Default
    private Map<String, Boolean> notificationEligibility = new LinkedHashMap<>();

    @Builder.Default
    private Map<String, Boolean> recommendationEligibility = new LinkedHashMap<>();

    private List<CompanyPolicyOverrideDto> activeOverrides;

    @Builder.Default
    private Instant evaluatedAt = Instant.now();
}


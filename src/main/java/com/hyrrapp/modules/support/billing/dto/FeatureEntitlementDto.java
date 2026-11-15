package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureEntitlementDto {
    private String featureCode;
    private String featureName;
    private String category;
    private boolean enabled;
    private String explanation;
    private String effectiveValueExplanation;
    private String valueType; // BOOLEAN, NUMERIC, UNLIMITED
    private Long quotaLimit;
    private Long numericLimit;
    private Long currentUsage;
    private Long remainingQuota;
}

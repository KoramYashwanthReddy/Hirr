package com.hyrrapp.modules.billing.capability.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompositeFeatureDecisionDto {

    private String featureKey;
    private String featureName;
    private boolean allowed;
    private String decision; // "ALLOWED" or "DENIED"
    private String denialCategory; // "NONE", "OPERATIONAL_FLAG", "PLAN_CAPABILITY", "SUBSCRIPTION_ENTITLEMENT", "QUOTA_LIMIT", "USER_PERMISSION", "DEPENDENCY_UNMET"
    private String reasonCode;
    private String message;
    private boolean operationalFlagEnabled;
    private boolean planCapabilityIncluded;
    private boolean subscriptionEntitled;
    private boolean userAuthorized;
    private Long effectiveLimit; // -1 for unlimited
    private Long currentUsage;
    private Long billingAccountId;
    private Long companyId;
    private LocalDateTime evaluatedAt;

    public static CompositeFeatureDecisionDto allow(
            String featureKey,
            String featureName,
            String reasonCode,
            String message,
            Long effectiveLimit,
            Long currentUsage,
            Long billingAccountId,
            Long companyId
    ) {
        return CompositeFeatureDecisionDto.builder()
                .featureKey(featureKey)
                .featureName(featureName)
                .allowed(true)
                .decision("ALLOWED")
                .denialCategory("NONE")
                .reasonCode(reasonCode)
                .message(message)
                .operationalFlagEnabled(true)
                .planCapabilityIncluded(true)
                .subscriptionEntitled(true)
                .userAuthorized(true)
                .effectiveLimit(effectiveLimit)
                .currentUsage(currentUsage)
                .billingAccountId(billingAccountId)
                .companyId(companyId)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    public static CompositeFeatureDecisionDto deny(
            String featureKey,
            String featureName,
            String denialCategory,
            String reasonCode,
            String message,
            boolean operationalFlagEnabled,
            boolean planCapabilityIncluded,
            boolean subscriptionEntitled,
            boolean userAuthorized,
            Long effectiveLimit,
            Long currentUsage,
            Long billingAccountId,
            Long companyId
    ) {
        return CompositeFeatureDecisionDto.builder()
                .featureKey(featureKey)
                .featureName(featureName)
                .allowed(false)
                .decision("DENIED")
                .denialCategory(denialCategory)
                .reasonCode(reasonCode)
                .message(message)
                .operationalFlagEnabled(operationalFlagEnabled)
                .planCapabilityIncluded(planCapabilityIncluded)
                .subscriptionEntitled(subscriptionEntitled)
                .userAuthorized(userAuthorized)
                .effectiveLimit(effectiveLimit)
                .currentUsage(currentUsage)
                .billingAccountId(billingAccountId)
                .companyId(companyId)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }
}

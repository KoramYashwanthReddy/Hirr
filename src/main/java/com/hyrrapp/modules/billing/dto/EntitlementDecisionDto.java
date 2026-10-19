package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EntitlementDecisionDto {

    private String featureCode;
    private String featureName;
    private String decision; // "ALLOWED" or "DENIED"
    private boolean allowed;
    private String reasonCode;
    private String message;
    private EntitlementValueType valueType;
    private Boolean effectiveBoolean;
    private Long effectiveLimit; // -1 for UNLIMITED
    private Long currentUsage;
    private Long billingAccountId;
    private Long subscriptionId;
    private SubscriptionStatus subscriptionStatus;
    private Long planVersionId;
    private String source; // "OVERRIDE", "PLAN", "PLATFORM_DEFAULT", "FREE_TIER"
    private LocalDateTime evaluatedAt;

    public static EntitlementDecisionDto allowed(
            String featureCode,
            String featureName,
            String reasonCode,
            String message,
            EntitlementValueType valueType,
            Boolean effectiveBoolean,
            Long effectiveLimit,
            Long currentUsage,
            Long billingAccountId,
            Long subscriptionId,
            SubscriptionStatus status,
            Long planVersionId,
            String source
    ) {
        return EntitlementDecisionDto.builder()
                .featureCode(featureCode)
                .featureName(featureName)
                .decision("ALLOWED")
                .allowed(true)
                .reasonCode(reasonCode)
                .message(message)
                .valueType(valueType)
                .effectiveBoolean(effectiveBoolean)
                .effectiveLimit(effectiveLimit)
                .currentUsage(currentUsage)
                .billingAccountId(billingAccountId)
                .subscriptionId(subscriptionId)
                .subscriptionStatus(status)
                .planVersionId(planVersionId)
                .source(source)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    public static EntitlementDecisionDto denied(
            String featureCode,
            String featureName,
            String reasonCode,
            String message,
            EntitlementValueType valueType,
            Long effectiveLimit,
            Long currentUsage,
            Long billingAccountId,
            Long subscriptionId,
            SubscriptionStatus status,
            Long planVersionId,
            String source
    ) {
        return EntitlementDecisionDto.builder()
                .featureCode(featureCode)
                .featureName(featureName)
                .decision("DENIED")
                .allowed(false)
                .reasonCode(reasonCode)
                .message(message)
                .valueType(valueType)
                .effectiveBoolean(false)
                .effectiveLimit(effectiveLimit)
                .currentUsage(currentUsage)
                .billingAccountId(billingAccountId)
                .subscriptionId(subscriptionId)
                .subscriptionStatus(status)
                .planVersionId(planVersionId)
                .source(source)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }
}

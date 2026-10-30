package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.*;

import java.util.Map;

/**
 * Authoritative summary answering the 6 core entitlement resolution questions:
 * 1. Which plan applies to the current principal?
 * 2. Which features are included in that plan?
 * 3. Is the subscription currently eligible for those features?
 * 4. Does the feature belong to the user's personal subscription or a company's subscription?
 * 5. Does an administrative permission independently authorize the operation?
 * 6. Is the feature subject to a usage limit?
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EntitlementResolutionSummaryDto {

    private Long userId;
    private Long companyId;
    private Long billingAccountId;
    private PlanAudience audience;

    // 1. Which plan applies?
    private Long planId;
    private String planCode;
    private String planName;
    private Long planVersionId;

    // 2. Which features are included in that plan?
    private Map<String, Boolean> featuresIncluded;

    // 3. Is the subscription currently eligible?
    private SubscriptionStatus subscriptionStatus;
    private boolean eligibleForPaidFeatures;
    private String eligibilityReason;

    // 4. Source of entitlement (INDIVIDUAL vs COMPANY)
    private String entitlementScope; // "INDIVIDUAL", "COMPANY", "OVERRIDE", "PLATFORM_ADMIN"

    // 5. Does an administrative permission independently authorize?
    private boolean administrativeBypass;

    // 6. Usage limits & quotas
    private Map<String, Long> numericLimits;
    private Map<String, Long> currentUsage;
    private Map<String, Long> remainingUsage;
    private Map<String, String> unavailableReasons;
}

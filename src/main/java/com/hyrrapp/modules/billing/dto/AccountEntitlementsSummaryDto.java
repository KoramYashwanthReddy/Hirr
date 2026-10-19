package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountEntitlementsSummaryDto {
    private Long billingAccountId;
    private PlanAudience audience;
    private Long subscriptionId;
    private SubscriptionStatus subscriptionStatus;
    private String planName;
    private String planCode;
    private Long planVersionId;
    private Map<String, Boolean> capabilities;
    private Map<String, Long> numericLimits;
    private Map<String, Long> currentUsage;
    private List<SubscriptionEntitlementDto> entitlements;
    private List<EntitlementOverrideDto> activeOverrides;
    private int availableAddonCredits;
}

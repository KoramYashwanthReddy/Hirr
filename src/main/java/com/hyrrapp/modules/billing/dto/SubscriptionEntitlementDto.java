package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entitlement.EntitlementSource;
import com.hyrrapp.modules.billing.entitlement.EntitlementStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionEntitlementDto {
    private Long id;
    private Long subscriptionId;
    private Long billingAccountId;
    private Long planId;
    private Long planVersionId;
    private String featureCode;
    private String featureName;
    private EntitlementValueType valueType;
    private Boolean booleanValue;
    private Long numericValue;
    private EntitlementSource source;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private EntitlementStatus status;
    private boolean currentlyEffective;
}

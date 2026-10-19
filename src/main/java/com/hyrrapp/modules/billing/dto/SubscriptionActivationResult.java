package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionActivationResult {
    private Long subscriptionId;
    private SubscriptionStatus status;
    private Long billingAccountId;
    private Long planId;
    private Long planVersionId;
    private Long paymentTransactionId;
    private String checkoutReference;
    private boolean activated;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private List<SubscriptionEntitlementDto> provisionedEntitlements;
    private String message;
}

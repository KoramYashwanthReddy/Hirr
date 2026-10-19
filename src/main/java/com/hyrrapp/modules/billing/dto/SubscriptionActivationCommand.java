package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionActivationCommand {
    private Long billingAccountId;
    private Long subscriptionId;
    private Long companyId;
    private Long userId;
    private PlanAudience audience;
    private Long planId;
    private Long planVersionId;
    private Long paymentTransactionId;
    private String checkoutReference;
    private BigDecimal authoritativeAmount;
    private String authoritativeCurrency;
    private String idempotencyKey;
    private String actorEmail;
    private String activationReason;
}

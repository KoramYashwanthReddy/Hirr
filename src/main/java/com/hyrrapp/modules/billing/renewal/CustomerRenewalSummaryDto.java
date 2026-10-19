package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerRenewalSummaryDto {
    private Long subscriptionId;
    private Long billingAccountId;
    private SubscriptionStatus status;
    private String planName;
    private String planCode;
    private BigDecimal renewalAmount;
    private String currency;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime nextBillingDate;
    private Boolean autoRenew;
    private boolean paymentRequired;
    private boolean inGracePeriod;
    private LocalDateTime gracePeriodEndDate;
    private String lastFailureReason;
    private String recurringConsentStatus;
}

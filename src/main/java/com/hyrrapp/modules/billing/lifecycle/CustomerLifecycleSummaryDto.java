package com.hyrrapp.modules.billing.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerLifecycleSummaryDto {
    private Long subscriptionId;
    private String status;
    private Long planId;
    private String planName;
    private String billingInterval;
    private BigDecimal currentPrice;
    private String currency;
    private LocalDateTime startDate;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime renewalDate;
    private LocalDateTime nextBillingDate;
    private LocalDateTime trialExpirationDate;
    private Boolean autoRenew;
    private boolean isCancelScheduled;
    private LocalDateTime scheduledCancellationAt;
    private LocalDateTime cancellationEffectiveDate;
    private LocalDateTime gracePeriodEndDate;
    private boolean isInGracePeriod;
    private boolean canCancel;
    private boolean canReverseCancellation;
    private String cancellationReason;
    private String subscriberType;
    private Long billingAccountId;
    private Long companyId;
    private String companyName;
    private Long pendingPlanId;
    private String pendingPlanName;
    private LocalDateTime pendingPlanEffectiveDate;
    private boolean hasActiveRecoveryCase;
    private Long recoveryCaseId;
    private String recoveryStatus;
    private List<String> features;
    private Integer seatCount;
    private Integer maxSeats;
}

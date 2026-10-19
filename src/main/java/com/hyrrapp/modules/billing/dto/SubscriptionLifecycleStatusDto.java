package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Data Transfer Object representing the authoritative lifecycle state, entitlement validity,
 * and permitted next transitions of a subscription.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionLifecycleStatusDto {

    private Long subscriptionId;
    private SubscriptionStatus status;
    private String statusDescription;
    private boolean entitled;
    private boolean billable;
    private boolean terminal;
    private Set<SubscriptionStatus> permittedNextStates;
    private LocalDateTime startDate;
    private LocalDateTime renewalDate;
    private LocalDateTime nextBillingDate;
    private LocalDateTime trialExpirationDate;
    private LocalDateTime canceledAt;
    private String cancellationReason;
    private LocalDateTime gracePeriodEndDate;
    private Integer retryCount;
    private Boolean autoRenew;
    private String paymentStatus;
    private LocalDateTime lastUpdatedAt;
}

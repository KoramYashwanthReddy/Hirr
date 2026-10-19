package com.hyrrapp.modules.billing.dto.superadmin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Super Admin summary view of a customer subscription record with operational metadata.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminSubscriptionSummaryDto {

    private Long id;
    private String subscriptionReference;
    private Long billingAccountId;
    private String billingAccountName;
    private Long companyId;
    private String companyName;
    private Long userId;
    private String userEmail;
    private Long planId;
    private String planName;
    private String planCode;
    private String planTier;
    private String status;
    private String subscriberType;
    private String billingInterval;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime nextBillingDate;
    private boolean autoRenew;
    private boolean inGracePeriod;
    private LocalDateTime gracePeriodEndDate;
    private boolean isPaymentRecoveryActive;
    private String recoveryCaseRef;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

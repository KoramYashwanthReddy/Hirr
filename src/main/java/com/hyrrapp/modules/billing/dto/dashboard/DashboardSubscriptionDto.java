package com.hyrrapp.modules.billing.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSubscriptionDto {
    private Long subscriptionId;
    private String planName;
    private String planCode;
    private String planTier;
    private String status;
    private String audience;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime nextBillingDate;
    private LocalDateTime nextResetDate;
    private boolean autoRenew;
    private boolean inGracePeriod;
    private LocalDateTime gracePeriodEndDate;
    private boolean isPaymentRecoveryActive;
    private Long recoveryCaseId;
    private String recoveryCaseRef;
}

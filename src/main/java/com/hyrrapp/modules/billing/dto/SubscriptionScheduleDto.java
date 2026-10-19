package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionScheduleDto {
    private Long subscriptionId;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private BillingIntervalUnit intervalUnit;
    private Integer intervalCount;
    private Integer anchorDay;
    private String billingInterval;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime nextRenewalDate;
    private LocalDateTime trialExpirationDate;
    private LocalDateTime lastSuccessfulRenewalDate;
    private Boolean autoRenew;
    private String status;
    private String timezone;
}

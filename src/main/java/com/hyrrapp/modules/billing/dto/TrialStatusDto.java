package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.TrialStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrialStatusDto {
    private Long subscriptionId;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private Long planId;
    private String planName;
    private TrialStatus trialStatus;
    private LocalDateTime trialStartDate;
    private LocalDateTime trialEndDate;
    private Long remainingDays;
    private Boolean expired;
    private Boolean converted;
    private BigDecimal regularPlanPrice;
    private String currency;
}

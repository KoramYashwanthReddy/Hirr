package com.hyrrapp.modules.billing.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContributingSubscriptionDto {
    private Long subscriptionId;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private String planCode;
    private String planName;
    private String subscriberType;
    private String currency;
    private BigDecimal contractualPrice;
    private String billingInterval;
    private BigDecimal normalizedMrr;
    private String status;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime createdAt;
}

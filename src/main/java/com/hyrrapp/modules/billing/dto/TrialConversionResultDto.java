package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrialConversionResultDto {
    private Long subscriptionId;
    private SubscriptionStatus status;
    private String transactionNo;
    private BigDecimal amountPaid;
    private String currency;
    private LocalDateTime paidPeriodStart;
    private LocalDateTime paidPeriodEnd;
    private boolean success;
    private String message;
}

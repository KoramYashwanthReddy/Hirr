package com.hyrrapp.modules.billing.usage.dto;

import com.hyrrapp.modules.billing.usage.RolloverStatus;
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
public class UsageRolloverDto {
    private Long id;
    private Long billingAccountId;
    private String metricKey;
    private LocalDateTime sourcePeriodStart;
    private LocalDateTime sourcePeriodEnd;
    private LocalDateTime targetPeriodStart;
    private LocalDateTime targetPeriodEnd;
    private BigDecimal rolloverQuantityGranted;
    private BigDecimal rolloverQuantityConsumed;
    private BigDecimal rolloverQuantityExpired;
    private BigDecimal remainingQuantity;
    private RolloverStatus status;
    private LocalDateTime expiresAt;
}

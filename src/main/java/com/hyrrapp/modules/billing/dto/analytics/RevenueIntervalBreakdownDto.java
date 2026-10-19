package com.hyrrapp.modules.billing.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueIntervalBreakdownDto {
    private String billingInterval;
    private long activeSubscribers;
    private BigDecimal totalMrr;
    private double percentageOfTotal;
}

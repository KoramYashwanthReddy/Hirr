package com.hyrrapp.modules.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanPerformanceDTO {
    private Long planId;
    private String planName;
    private String audience;
    private String billingInterval;
    private BigDecimal price;
    private long activeSubscribers;
    private long newSubscriptions;
    private long renewals;
    private long cancellations;
    private BigDecimal periodGrossRevenue;
    private BigDecimal periodRefunds;
    private BigDecimal periodNetRevenue;
    private BigDecimal mrrContribution;
    private double distributionPercentage;
}

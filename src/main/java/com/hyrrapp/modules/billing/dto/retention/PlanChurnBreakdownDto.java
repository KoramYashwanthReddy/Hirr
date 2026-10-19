package com.hyrrapp.modules.billing.dto.retention;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanChurnBreakdownDto {
    private Long planId;
    private String planCode;
    private String planName;
    private String billingInterval;
    private long activeSubscribers;
    private long churnedSubscribers;
    private double churnRate;
    private BigDecimal churnedMrr;
}

package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanChangeType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EligiblePlanDto {
    private Long planId;
    private Long planVersionId;
    private String name;
    private String code;
    private String description;
    private BigDecimal price;
    private String currency;
    private BillingInterval billingInterval;
    private Integer trialPeriodDays;
    private boolean isCurrent;
    private PlanChangeType changeType;
    private BigDecimal priceDifference;
    private Integer maxSeats;
    private List<String> features;
    private Map<String, Object> featureLimits;
    private boolean recommended;
}

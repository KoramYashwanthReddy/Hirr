package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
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
public class CreatePlanDraftRequest {
    private String name;
    private String code;
    private String description;
    private PlanAudience audience;
    private BillingInterval billingInterval;
    private BigDecimal price;
    private String currency;
    private Integer trialPeriodDays;
    private List<String> features;
    private Map<String, Object> featureLimits;
    private Integer displayOrder;
    private boolean publishImmediately;
    private String changeSummary;
}

package com.hyrrapp.modules.billing.planbuilder.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanSummaryDto {
    private Long id;
    private String code;
    private String name;
    private String description;
    private PlanAudience audience;
    private BillingInterval billingInterval;
    private BigDecimal price;
    private String currency;
    private PlanStatus status;
    private Integer trialPeriodDays;
    private Integer displayOrder;
    private int featureCount;
    private Long version;
    private LocalDateTime updatedAt;
}


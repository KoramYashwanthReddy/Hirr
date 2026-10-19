package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PriceStatus;
import com.hyrrapp.modules.billing.entity.PricingType;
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
public class PriceHistoryDto {
    private Long id;
    private Long planId;
    private Long planVersionId;
    private String planCode;
    private BigDecimal amount;
    private String currency;
    private BillingInterval billingInterval;
    private PricingType pricingType;
    private PriceStatus status;
    private LocalDateTime effectiveStartDate;
    private LocalDateTime effectiveEndDate;
    private String changeReason;
    private Long supersededPriceId;
    private String createdBy;
    private LocalDateTime createdAt;
}

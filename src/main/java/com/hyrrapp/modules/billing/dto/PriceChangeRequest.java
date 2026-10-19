package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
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
public class PriceChangeRequest {
    private BigDecimal amount;
    private String currency;
    private BillingInterval billingInterval;
    private PricingType pricingType;
    private LocalDateTime effectiveStartDate;
    private String changeReason;
    private Long planVersionId;
}

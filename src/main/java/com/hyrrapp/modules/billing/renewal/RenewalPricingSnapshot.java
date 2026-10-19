package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RenewalPricingSnapshot {
    private Long planId;
    private Long planVersionId;
    private String planCode;
    private BillingInterval billingInterval;
    private BigDecimal baseAmount;
    private BigDecimal discountAmount;
    private BigDecimal finalAmount;
    private String currency;
    private String pricingType;
    private String snapshotJson;
    private LocalDateTime calculatedAt;
}

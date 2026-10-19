package com.hyrrapp.modules.billing.cache;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CachedPriceDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long planId;
    private Long planVersionId;
    private String planCode;
    private String planName;
    private BillingInterval billingInterval;
    private String currency;
    private BigDecimal price;
    private Integer trialPeriodDays;
    private LocalDateTime effectiveStartDate;
    private LocalDateTime effectiveEndDate;
    private LocalDateTime cachedAt;
}

package com.hyrrapp.modules.billing.cache;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CachedSubscriptionSummaryDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long subscriptionId;
    private Long billingAccountId;
    private Long companyId;
    private Long planId;
    private Long planVersionId;
    private String planCode;
    private String planName;
    private SubscriptionStatus status;
    private BillingInterval billingInterval;
    private BigDecimal contractedPrice;
    private String currency;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private boolean cancelAtPeriodEnd;
    private boolean inTrial;
    private LocalDateTime cachedAt;
}

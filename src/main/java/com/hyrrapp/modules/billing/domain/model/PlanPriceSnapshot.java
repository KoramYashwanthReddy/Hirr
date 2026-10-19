package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PricingType;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Immutable value object representing a resolved commercial price snapshot.
 */
@Getter
@ToString
public final class PlanPriceSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long planId;
    private final String planCode;
    private final Long planVersionId;
    private final Money money;
    private final BillingInterval billingInterval;
    private final PricingType pricingType;
    private final LocalDateTime effectiveStartDate;
    private final LocalDateTime evaluationTimestamp;
    private final Long priceHistoryId;

    @Builder
    public PlanPriceSnapshot(Long planId,
                             String planCode,
                             Long planVersionId,
                             Money money,
                             BillingInterval billingInterval,
                             PricingType pricingType,
                             LocalDateTime effectiveStartDate,
                             LocalDateTime evaluationTimestamp,
                             Long priceHistoryId) {
        if (planId == null) {
            throw new InvalidDomainInvariantException("Plan ID cannot be null in price snapshot");
        }
        if (planCode == null || planCode.isBlank()) {
            throw new InvalidDomainInvariantException("Plan code cannot be blank in price snapshot");
        }
        if (money == null) {
            throw new InvalidDomainInvariantException("Money amount cannot be null in price snapshot");
        }
        if (billingInterval == null) {
            throw new InvalidDomainInvariantException("Billing interval cannot be null in price snapshot");
        }
        this.planId = planId;
        this.planCode = planCode;
        this.planVersionId = planVersionId;
        this.money = money;
        this.billingInterval = billingInterval;
        this.pricingType = pricingType != null ? pricingType : PricingType.STANDARD;
        this.effectiveStartDate = effectiveStartDate != null ? effectiveStartDate : LocalDateTime.now();
        this.evaluationTimestamp = evaluationTimestamp != null ? evaluationTimestamp : LocalDateTime.now();
        this.priceHistoryId = priceHistoryId;
    }

    public BigDecimal getAmount() {
        return money.getAmount();
    }

    public String getCurrency() {
        return money.getCurrency();
    }
}

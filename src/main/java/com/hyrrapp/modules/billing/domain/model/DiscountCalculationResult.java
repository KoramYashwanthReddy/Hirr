package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.entity.CouponDuration;
import com.hyrrapp.modules.billing.entity.DiscountType;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;

@Value
@Builder
public class DiscountCalculationResult {

    String couponCode;
    DiscountType discountType;
    BigDecimal discountValue;
    BigDecimal eligibleAmount;
    BigDecimal discountAmount;
    BigDecimal finalAmount;
    String currency;
    CouponDuration duration;
    Integer durationInMonths;
    boolean valid;
    String rejectionReason;

    public BigDecimal getBaseAmount() {
        return eligibleAmount;
    }
}

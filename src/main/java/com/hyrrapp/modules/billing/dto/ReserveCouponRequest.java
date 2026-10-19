package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReserveCouponRequest {

    private String code;
    private String couponCode;

    public String getCouponCode() {
        return couponCode != null && !couponCode.isBlank() ? couponCode : code;
    }

    public String getCode() {
        return getCouponCode();
    }

    private Long planId;

    private BillingInterval billingInterval;

    private BigDecimal purchaseAmount;

    private String currency;

    private Long subscriptionId;

    private String idempotencyKey;
}

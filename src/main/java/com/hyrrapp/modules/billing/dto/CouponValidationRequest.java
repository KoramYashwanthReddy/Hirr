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
public class CouponValidationRequest {

    private String code;
    private String couponCode;

    public String getCode() {
        return code != null && !code.isBlank() ? code : couponCode;
    }

    public String getCouponCode() {
        return getCode();
    }

    private Long planId;

    private BillingInterval billingInterval;

    /**
     * Optional custom purchase amount (e.g. for prorated plan changes). If null, plan price is resolved.
     */
    private BigDecimal purchaseAmount;

    private String currency;
}

package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.CouponDuration;
import com.hyrrapp.modules.billing.entity.DiscountType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CouponValidationResponse {

    private boolean valid;
    private String code;
    private String name;
    private DiscountType discountType;
    private BigDecimal discountValue;
    private BigDecimal originalAmount;
    private BigDecimal discountAmount;
    private BigDecimal finalAmount;
    private String currency;
    private CouponDuration duration;
    private Integer durationInMonths;
    private String rejectionReason;

    public boolean isEligible() {
        return valid;
    }

    public String getCouponCode() {
        return code;
    }
}

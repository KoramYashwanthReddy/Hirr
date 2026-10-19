package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.CouponDuration;
import com.hyrrapp.modules.billing.entity.DiscountType;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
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
public class UpdateCouponRequest {

    @Size(max = 150, message = "Coupon name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private DiscountType discountType;

    @DecimalMin(value = "0.01", message = "Discount value must be greater than zero")
    private BigDecimal discountValue;

    private String currency;

    private BigDecimal maxDiscountAmount;

    private BigDecimal minPurchaseAmount;

    private CouponDuration duration;

    private Integer durationInMonths;

    private Integer globalRedemptionLimit;

    private Integer perCustomerRedemptionLimit;

    private String applicablePlanIds;

    private BillingInterval applicableInterval;

    private PlanAudience applicableAudience;

    private Boolean firstTimeCustomerOnly;

    private LocalDateTime validFrom;

    private LocalDateTime validUntil;
}

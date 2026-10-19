package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.CouponDuration;
import com.hyrrapp.modules.billing.entity.DiscountType;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class CreateCouponRequest {

    @NotBlank(message = "Coupon code is required")
    @Size(min = 3, max = 50, message = "Coupon code must be between 3 and 50 characters")
    private String code;

    @NotBlank(message = "Coupon name is required")
    @Size(max = 150, message = "Coupon name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @NotNull(message = "Discount type is required")
    private DiscountType discountType;

    @NotNull(message = "Discount value is required")
    @DecimalMin(value = "0.01", message = "Discount value must be greater than zero")
    private BigDecimal discountValue;

    @Builder.Default
    private String currency = "INR";

    private BigDecimal maxDiscountAmount;

    @Builder.Default
    private BigDecimal minPurchaseAmount = BigDecimal.ZERO;

    @Builder.Default
    private CouponDuration duration = CouponDuration.ONCE;

    private Integer durationInMonths;

    private Integer globalRedemptionLimit;

    @Builder.Default
    private Integer perCustomerRedemptionLimit = 1;

    private String applicablePlanIds;

    private BillingInterval applicableInterval;

    private PlanAudience applicableAudience;

    @Builder.Default
    private Boolean firstTimeCustomerOnly = false;

    private LocalDateTime validFrom;

    private LocalDateTime validUntil;
}

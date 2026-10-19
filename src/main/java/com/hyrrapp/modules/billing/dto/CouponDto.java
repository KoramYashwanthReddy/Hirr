package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.*;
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
public class CouponDto {

    private Long id;
    private String code;
    private String name;
    private String description;
    private DiscountType discountType;
    private BigDecimal discountValue;
    private String currency;
    private BigDecimal maxDiscountAmount;
    private BigDecimal minPurchaseAmount;
    private CouponStatus status;
    private CouponDuration duration;
    private Integer durationInMonths;
    private Integer globalRedemptionLimit;
    private Integer redemptionCount;
    private Integer perCustomerRedemptionLimit;
    private String applicablePlanIds;
    private BillingInterval applicableInterval;
    private PlanAudience applicableAudience;
    private Boolean firstTimeCustomerOnly;
    private LocalDateTime validFrom;
    private LocalDateTime validUntil;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

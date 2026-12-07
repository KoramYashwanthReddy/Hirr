package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.DiscountType;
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
public class AvailableCouponDto {
    private String code;
    private String name;
    private String description;
    private DiscountType discountType;
    private BigDecimal discountValue;
    private String currency;
    private BigDecimal minPurchaseAmount;
    private LocalDateTime validUntil;
    private boolean eligible;
    private BigDecimal discountAmount;
    private BigDecimal finalAmount;
    private String rejectionReason;
}

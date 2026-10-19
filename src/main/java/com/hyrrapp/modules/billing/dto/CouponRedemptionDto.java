package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.RedemptionStatus;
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
public class CouponRedemptionDto {

    private String redemptionKey;
    private Long couponId;
    private String couponCode;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private Long subscriptionId;
    private Long transactionId;
    private Long invoiceId;
    private RedemptionStatus status;
    private BigDecimal originalAmount;
    private BigDecimal discountAmount;
    private BigDecimal finalAmount;
    private String currency;
    private LocalDateTime reservedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime appliedAt;
    private LocalDateTime releasedAt;
    private String releaseReason;
}

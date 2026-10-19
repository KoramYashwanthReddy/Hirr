package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import lombok.*;

import java.math.BigDecimal;

/**
 * Server-authoritative checkout preview response detailing financial line items,
 * validated promotional discounts, taxes, seats, and final payable amount.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutPreviewResponse {

    private Long planId;
    private String planName;
    private String planCode;
    private PlanAudience audience;
    private BillingInterval billingInterval;
    private String currency;

    private BigDecimal basePrice;
    private BigDecimal baseAmount;

    @Builder.Default
    private Integer seatQuantity = 1;
    private BigDecimal seatUnitPrice;
    private BigDecimal seatTotalAmount;

    private String couponCode;
    private boolean couponApplied;
    private BigDecimal discountAmount;
    private String couponMessage;

    private BigDecimal taxRate;
    private BigDecimal taxAmount;

    private BigDecimal finalPayableAmount;
    private boolean zeroPaymentRequired;
    private int trialPeriodDays;

    private String nextBillingDate;
    private String cancellationPolicy;
}

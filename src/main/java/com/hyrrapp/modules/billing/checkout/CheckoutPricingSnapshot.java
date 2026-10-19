package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Immutable snapshot capturing authoritative financial terms shown to and confirmed by customer.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutPricingSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long planId;
    private Long planVersionId;
    private String planCode;
    private String planName;
    private BillingInterval billingInterval;
    private String currency;

    private BigDecimal basePrice;
    private BigDecimal baseAmount;

    // Coupon details
    private String couponCode;
    private String discountType;
    private BigDecimal discountValue;
    private BigDecimal discountAmount;

    // Proration details (for Plan Changes)
    private BigDecimal prorationCredit;
    private BigDecimal prorationDebit;
    private BigDecimal prorationNetAdjustment;

    // Tax
    private BigDecimal taxRate;
    private BigDecimal taxAmount;

    // Final authoritative charge
    private BigDecimal payableAmount;

    private LocalDateTime effectiveAt;
    private String termsHash;
}

package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutSessionDto {

    private Long id;
    private String checkoutReference;
    private Long billingAccountId;
    private Long userId;
    private Long companyId;
    private CheckoutOperationType operationType;
    private Long subscriptionId;

    private Long planId;
    private Long planVersionId;
    private String planCode;
    private String planName;
    private BillingInterval billingInterval;

    private CheckoutStatus status;
    private String currency;

    private BigDecimal baseAmount;
    private BigDecimal discountAmount;
    private BigDecimal prorationAmount;
    private BigDecimal taxAmount;
    private BigDecimal payableAmount;

    private String couponCode;
    private PaymentProviderType provider;
    private String providerOrderId;
    private Long paymentTransactionId;

    private LocalDateTime expiresAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime completedAt;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;

    private boolean zeroPaymentRequired;
    private boolean retryEligible;
    private boolean cancellable;

    private CheckoutPricingSnapshot pricingSnapshot;
}

package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutOrderResponse {
    private String transactionNo;
    private Long internalTransactionId;
    private PaymentProviderType provider;
    private String providerOrderId;
    private BigDecimal amount;
    private BigDecimal discountAmount;
    private BigDecimal finalAmount;
    private String currency;
    private String checkoutKeyId;
    private Long planId;
    private String planName;
    private BillingInterval billingInterval;
    private PaymentNormalizedStatus status;
    private String couponCode;
    private boolean zeroPaymentRequired;
    private String clientActionUrl;
}

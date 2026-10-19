package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutPaymentOrderDto {

    private String checkoutReference;
    private Long paymentTransactionId;
    private String transactionNo;
    private PaymentProviderType provider;
    private String providerOrderId;
    private String checkoutKeyId;
    private BigDecimal payableAmount;
    private String currency;
    private CheckoutStatus status;
    private boolean zeroPaymentRequired;
    private LocalDateTime expiresAt;
    private String clientNotes;
}

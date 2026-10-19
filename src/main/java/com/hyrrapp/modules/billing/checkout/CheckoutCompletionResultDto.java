package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutCompletionResultDto {

    private String checkoutReference;
    private CheckoutStatus checkoutStatus;
    private boolean verified;

    private Long subscriptionId;
    private SubscriptionStatus subscriptionStatus;

    private Long paymentTransactionId;
    private String transactionNo;
    private String providerPaymentId;

    private Long invoiceId;
    private String invoiceNumber;

    private BigDecimal amountPaid;
    private String currency;

    private LocalDateTime completedAt;
    private String message;
}

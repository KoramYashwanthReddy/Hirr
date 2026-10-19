package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecurringPaymentRequest {
    private Long subscriptionId;
    private Long billingAccountId;
    private String renewalOccurrenceRef;
    private BigDecimal amount;
    private String currency;
    private PaymentProviderType provider;
    private String customerId;
    private String mandateId;
    private String paymentMethodToken;
    private String idempotencyKey;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
}

package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InitiatePaymentRequest {

    private PaymentProviderType provider;
    private String idempotencyKey;
    private String notes;
}

package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecurringPaymentResult {
    private PaymentProviderType provider;
    private String providerOrderId;
    private String providerPaymentId;
    private PaymentNormalizedStatus status;
    private boolean signatureVerified;
    private BigDecimal amount;
    private String currency;
    private String rawResponse;
    private String failureReason;
    private RenewalFailureCategory failureCategory;
    private boolean requiresCustomerAction;
    private boolean timeoutOrUnknown;
}

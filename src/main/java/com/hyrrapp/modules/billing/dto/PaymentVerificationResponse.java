package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentVerificationResponse {
    private boolean verified;
    private String transactionNo;
    private String providerPaymentId;
    private TransactionStatus status;
    private Long subscriptionId;
    private SubscriptionStatus subscriptionStatus;
    private Long invoiceId;
    private String invoiceNo;
    private String message;
}

package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerPaymentStatusDto {
    private String transactionNo;
    private Long transactionId;
    private Long billingAccountId;
    private BigDecimal amount;
    private String currency;
    private PaymentProviderType provider;
    private String providerOrderId;
    private String providerPaymentId;
    private TransactionStatus status;
    private PaymentNormalizedStatus normalizedStatus;
    private LocalDateTime createdAt;
    private String failureReason;
    private Long subscriptionId;
    private boolean subscriptionActive;
    private boolean retryEligible;
}

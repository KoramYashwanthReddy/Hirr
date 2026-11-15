package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentInvestigationDto {
    private Long transactionId;
    private String transactionNo;
    private Long billingAccountId;
    private Long subscriptionId;
    private Long customerId;
    private String customerType;
    private String customerEmail;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String maskedCardNumber;
    private String provider;
    private String providerOrderId;
    private String providerPaymentId;
    private String failureCode;
    private String failureReason;
    private LocalDateTime createdAt;
    private Boolean isDuplicateRisk;
}


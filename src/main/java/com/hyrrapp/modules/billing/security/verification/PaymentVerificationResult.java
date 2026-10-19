package com.hyrrapp.modules.billing.security.verification;

import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Authoritative result of payment cryptographic and server-to-server verification.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentVerificationResult {

    private boolean verified;
    private PaymentVerificationOutcome outcome;
    private String transactionNo;
    private Long transactionId;
    private Long billingAccountId;

    private String providerOrderId;
    private String providerPaymentId;
    private String provider;

    private BigDecimal expectedAmount;
    private BigDecimal authoritativeAmount;
    private String currency;

    private PaymentNormalizedStatus normalizedStatus;
    private String verificationMethod;
    private LocalDateTime verifiedAt;
    private String discrepancyReason;

    private Long subscriptionId;
    private Long invoiceId;
    private String message;
}

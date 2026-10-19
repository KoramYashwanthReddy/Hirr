package com.hyrrapp.modules.billing.dto.superadmin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Super Admin payment transaction exploration DTO.
 * Explicitly excludes raw cards, CVVs, private provider credentials, or unredacted webhook secrets.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminPaymentTransactionDto {

    private Long id;
    private String transactionNo;
    private Long billingAccountId;
    private Long subscriptionId;
    private Long customerId;
    private String customerType;
    private String customerName;
    private String customerEmail;
    private String transactionType;
    private BigDecimal amount;
    private String currency;
    private String provider;
    private String providerOrderId;
    private String providerPaymentId;
    private String status;
    private String failureCode;
    private String failureReason;
    private String idempotencyKey;
    private String verificationOutcome;
    private String verificationMethod;
    private String verificationDiscrepancy;
    private LocalDateTime verifiedAt;
    private String verifiedBy;
    private LocalDateTime lastStatusCheckAt;
    private boolean isUnknownOutcome;
    private boolean isReconciled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

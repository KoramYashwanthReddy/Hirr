package com.hyrrapp.modules.billing.dto.superadmin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Super Admin recovery (dunning) case DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminRecoveryCaseDto {

    private Long id;
    private String recoveryCaseRef;
    private Long subscriptionId;
    private Long billingAccountId;
    private Long customerId;
    private String customerType;
    private String customerName;
    private String customerEmail;
    private Long invoiceId;
    private Long paymentTransactionId;
    private String provider;
    private String failureCategory;
    private String status;
    private int attemptCount;
    private int maxAttempts;
    private LocalDateTime firstFailedAt;
    private LocalDateTime lastAttemptAt;
    private LocalDateTime nextRetryAt;
    private LocalDateTime recoveryDeadline;
    private LocalDateTime gracePeriodEndDate;
    private boolean inGracePeriod;
    private BigDecimal outstandingAmount;
    private String currency;
    private String resolutionNotes;
    private boolean eligibleForManualRetry;
    private LocalDateTime createdAt;
}

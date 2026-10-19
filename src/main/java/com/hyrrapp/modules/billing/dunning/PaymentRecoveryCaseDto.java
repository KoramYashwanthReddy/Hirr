package com.hyrrapp.modules.billing.dunning;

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
public class PaymentRecoveryCaseDto {

    private Long id;
    private String recoveryCaseRef;
    private Long subscriptionId;
    private Long billingAccountId;
    private Long customerId;
    private String customerType;
    private String renewalOccurrenceRef;
    private Long invoiceId;
    private Long paymentTransactionId;
    private String provider;
    private String providerOrderId;
    private String providerPaymentId;
    private String failureCategory;
    private String status;
    private int attemptCount;
    private int maxAttempts;
    private LocalDateTime firstFailedAt;
    private LocalDateTime lastAttemptAt;
    private LocalDateTime nextRetryAt;
    private LocalDateTime recoveryDeadline;
    private LocalDateTime gracePeriodEndDate;
    private BigDecimal amount;
    private String currency;
    private Boolean customerActionRequired;
    private String customerActionType;
    private String customerSafeMessage;
    private String internalErrorDetails;
    private String lockedBy;
    private LocalDateTime lockedUntil;
    private String reconciliationNotes;
    private String reconciledBy;
    private LocalDateTime completedAt;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static PaymentRecoveryCaseDto fromEntity(PaymentRecoveryCaseEntity entity) {
        if (entity == null) return null;
        return PaymentRecoveryCaseDto.builder()
                .id(entity.getId())
                .recoveryCaseRef(entity.getRecoveryCaseRef())
                .subscriptionId(entity.getSubscriptionId())
                .billingAccountId(entity.getBillingAccountId())
                .customerId(entity.getCustomerId())
                .customerType(entity.getCustomerType() != null ? entity.getCustomerType().name() : null)
                .renewalOccurrenceRef(entity.getRenewalOccurrenceRef())
                .invoiceId(entity.getInvoiceId())
                .paymentTransactionId(entity.getPaymentTransactionId())
                .provider(entity.getProvider() != null ? entity.getProvider().name() : null)
                .providerOrderId(entity.getProviderOrderId())
                .providerPaymentId(entity.getProviderPaymentId())
                .failureCategory(entity.getFailureCategory() != null ? entity.getFailureCategory().name() : null)
                .status(entity.getStatus() != null ? entity.getStatus().name() : null)
                .attemptCount(entity.getAttemptCount())
                .maxAttempts(entity.getMaxAttempts())
                .firstFailedAt(entity.getFirstFailedAt())
                .lastAttemptAt(entity.getLastAttemptAt())
                .nextRetryAt(entity.getNextRetryAt())
                .recoveryDeadline(entity.getRecoveryDeadline())
                .gracePeriodEndDate(entity.getGracePeriodEndDate())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .customerActionRequired(entity.getCustomerActionRequired())
                .customerActionType(entity.getCustomerActionType())
                .customerSafeMessage(entity.getCustomerSafeMessage())
                .internalErrorDetails(entity.getInternalErrorDetails())
                .lockedBy(entity.getLockedBy())
                .lockedUntil(entity.getLockedUntil())
                .reconciliationNotes(entity.getReconciliationNotes())
                .reconciledBy(entity.getReconciledBy())
                .completedAt(entity.getCompletedAt())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

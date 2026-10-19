package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionRenewalDto {
    private Long id;
    private Long subscriptionId;
    private Long billingAccountId;
    private String renewalOccurrenceRef;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private LocalDateTime scheduledRenewalTime;
    private RenewalStatus status;
    private Long planId;
    private Long planVersionId;
    private String planCode;
    private BillingInterval billingInterval;
    private BigDecimal amount;
    private String currency;
    private Long paymentTransactionId;
    private PaymentProviderType provider;
    private String providerOrderId;
    private String providerPaymentId;
    private String idempotencyKey;
    private Integer attemptCount;
    private LocalDateTime lastAttemptAt;
    private LocalDateTime nextRetryAt;
    private LocalDateTime completedAt;
    private RenewalFailureCategory failureCategory;
    private String failureReason;
    private String reconciliationStatus;
    private LocalDateTime createdAt;

    public static SubscriptionRenewalDto fromEntity(SubscriptionRenewalEntity entity) {
        if (entity == null) return null;
        return SubscriptionRenewalDto.builder()
                .id(entity.getId())
                .subscriptionId(entity.getSubscriptionId())
                .billingAccountId(entity.getBillingAccountId())
                .renewalOccurrenceRef(entity.getRenewalOccurrenceRef())
                .periodStart(entity.getPeriodStart())
                .periodEnd(entity.getPeriodEnd())
                .scheduledRenewalTime(entity.getScheduledRenewalTime())
                .status(entity.getStatus())
                .planId(entity.getPlanId())
                .planVersionId(entity.getPlanVersionId())
                .planCode(entity.getPlanCode())
                .billingInterval(entity.getBillingInterval())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .paymentTransactionId(entity.getPaymentTransactionId())
                .provider(entity.getProvider())
                .providerOrderId(entity.getProviderOrderId())
                .providerPaymentId(entity.getProviderPaymentId())
                .idempotencyKey(entity.getIdempotencyKey())
                .attemptCount(entity.getAttemptCount())
                .lastAttemptAt(entity.getLastAttemptAt())
                .nextRetryAt(entity.getNextRetryAt())
                .completedAt(entity.getCompletedAt())
                .failureCategory(entity.getFailureCategory())
                .failureReason(entity.getFailureReason())
                .reconciliationStatus(entity.getReconciliationStatus())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

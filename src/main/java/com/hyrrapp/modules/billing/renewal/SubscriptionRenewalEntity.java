package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Durable record of an individual subscription billing-period renewal occurrence.
 * Enforced by unique constraint uq_sub_renewal_occurrence (subscription_id, period_start, period_end).
 */
@Entity
@Table(name = "billing_subscription_renewals", indexes = {
        @Index(name = "idx_renewal_sub_id", columnList = "subscription_id"),
        @Index(name = "idx_renewal_account_id", columnList = "billing_account_id"),
        @Index(name = "idx_renewal_status", columnList = "status, next_retry_at"),
        @Index(name = "idx_renewal_scheduled", columnList = "scheduled_renewal_time"),
        @Index(name = "idx_renewal_lock", columnList = "locked_until"),
        @Index(name = "idx_renewal_created", columnList = "created_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionRenewalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "renewal_occurrence_ref", nullable = false, unique = true, length = 128)
    private String renewalOccurrenceRef;

    @Column(name = "period_start", nullable = false)
    private LocalDateTime periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDateTime periodEnd;

    @Column(name = "scheduled_renewal_time", nullable = false)
    private LocalDateTime scheduledRenewalTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private RenewalStatus status = RenewalStatus.SCHEDULED;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "plan_version_id")
    private Long planVersionId;

    @Column(name = "plan_code", length = 100)
    private String planCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_interval", nullable = false, length = 30)
    private BillingInterval billingInterval;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "pricing_snapshot_json", columnDefinition = "TEXT")
    private String pricingSnapshotJson;

    @Column(name = "payment_transaction_id")
    private Long paymentTransactionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private PaymentProviderType provider = PaymentProviderType.RAZORPAY;

    @Column(name = "provider_order_id", length = 128)
    private String providerOrderId;

    @Column(name = "provider_payment_id", length = 128)
    private String providerPaymentId;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "mandate_id", length = 128)
    private String mandateId;

    @Column(name = "payment_method_token", length = 128)
    private String paymentMethodToken;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "locked_by", length = 128)
    private String lockedBy;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", length = 64)
    private RenewalFailureCategory failureCategory;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "reconciliation_status", length = 32)
    private String reconciliationStatus;

    @Column(name = "reconciliation_notes", columnDefinition = "TEXT")
    private String reconciliationNotes;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isTerminal() {
        return status == RenewalStatus.COMPLETED
                || status == RenewalStatus.CANCELLED
                || status == RenewalStatus.FAILED_FINAL;
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }
}

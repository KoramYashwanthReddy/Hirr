package com.hyrrapp.modules.billing.dunning;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Persistent domain entity tracking an ongoing payment recovery case.
 */
@Entity
@Table(name = "billing_payment_recovery_cases", indexes = {
        @Index(name = "idx_recovery_sub_id", columnList = "subscription_id"),
        @Index(name = "idx_recovery_account_id", columnList = "billing_account_id"),
        @Index(name = "idx_recovery_status_retry", columnList = "status, next_retry_at"),
        @Index(name = "idx_recovery_locked_until", columnList = "locked_until"),
        @Index(name = "idx_recovery_created_at", columnList = "created_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRecoveryCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recovery_case_ref", nullable = false, unique = true, length = 128)
    private String recoveryCaseRef;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "customer_type", nullable = false, length = 32)
    @Builder.Default
    private PlanAudience customerType = PlanAudience.COMPANY;

    @Column(name = "renewal_occurrence_ref", length = 128)
    private String renewalOccurrenceRef;

    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "payment_transaction_id")
    private Long paymentTransactionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 32)
    @Builder.Default
    private PaymentProviderType provider = PaymentProviderType.RAZORPAY;

    @Column(name = "provider_order_id", length = 128)
    private String providerOrderId;

    @Column(name = "provider_payment_id", length = 128)
    private String providerPaymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", nullable = false, length = 64)
    private PaymentFailureCategory failureCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private RecoveryStatus status = RecoveryStatus.OPEN;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private int attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private int maxAttempts = 3;

    @Column(name = "first_failed_at", nullable = false)
    @Builder.Default
    private LocalDateTime firstFailedAt = LocalDateTime.now();

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "recovery_deadline", nullable = false)
    private LocalDateTime recoveryDeadline;

    @Column(name = "grace_period_end_date")
    private LocalDateTime gracePeriodEndDate;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "customer_action_required", nullable = false)
    @Builder.Default
    private Boolean customerActionRequired = false;

    @Column(name = "customer_action_type", length = 64)
    private String customerActionType;

    @Column(name = "customer_safe_message", length = 500)
    private String customerSafeMessage;

    @Column(name = "internal_error_details", columnDefinition = "TEXT")
    private String internalErrorDetails;

    @Column(name = "locked_by", length = 128)
    private String lockedBy;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "last_notification_type", length = 64)
    private String lastNotificationType;

    @Column(name = "last_notified_at")
    private LocalDateTime lastNotifiedAt;

    @Column(name = "reconciliation_notes", columnDefinition = "TEXT")
    private String reconciliationNotes;

    @Column(name = "reconciled_by", length = 128)
    private String reconciledBy;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (firstFailedAt == null) firstFailedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public boolean isTerminal() {
        return status != null && status.isTerminal();
    }
}

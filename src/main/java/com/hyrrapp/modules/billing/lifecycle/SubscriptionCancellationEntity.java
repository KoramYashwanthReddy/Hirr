package com.hyrrapp.modules.billing.lifecycle;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_subscription_cancellations", indexes = {
        @Index(name = "idx_cancellation_sub_status", columnList = "subscription_id, status"),
        @Index(name = "idx_cancellation_due", columnList = "status, scheduled_effective_date"),
        @Index(name = "idx_cancellation_account", columnList = "billing_account_id"),
        @Index(name = "idx_cancellation_created_at", columnList = "created_at DESC"),
        @Index(name = "uk_cancellation_subscription_idempotency", columnList = "subscription_id, idempotency_key", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionCancellationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cancellation_ref", nullable = false, unique = true, length = 128)
    private String cancellationRef;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancellation_type", nullable = false, length = 32)
    @Builder.Default
    private CancellationType cancellationType = CancellationType.END_OF_PERIOD;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private CancellationStatus status = CancellationStatus.SCHEDULED;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "scheduled_effective_date", nullable = false)
    private LocalDateTime scheduledEffectiveDate;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "feedback", length = 1000)
    private String feedback;

    @Column(name = "requested_by", nullable = false, length = 128)
    private String requestedBy;

    @Column(name = "revoked_by", length = 128)
    private String revokedBy;

    @Column(name = "idempotency_key", length = 128, unique = true)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        if (this.requestedAt == null) {
            this.requestedAt = LocalDateTime.now();
        }
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

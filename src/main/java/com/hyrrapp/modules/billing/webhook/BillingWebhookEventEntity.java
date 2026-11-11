package com.hyrrapp.modules.billing.webhook;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Durable persistence entity for incoming payment provider webhook events.
 * Enforces provider event uniqueness, idempotency, retry scheduling, and failure categorization.
 */
@Entity
@Table(name = "billing_webhook_events",
        uniqueConstraints = @UniqueConstraint(name = "uq_billing_webhook_provider_event", columnNames = {"provider", "provider_event_id"}),
        indexes = {
                @Index(name = "idx_bwh_provider_event", columnList = "provider, provider_event_id"),
                @Index(name = "idx_bwh_status_retry", columnList = "status, next_retry_at"),
                @Index(name = "idx_bwh_order_id", columnList = "provider_order_id"),
                @Index(name = "idx_bwh_payment_id", columnList = "provider_payment_id"),
                @Index(name = "idx_bwh_created_at", columnList = "created_at")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingWebhookEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 100)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 50)
    @Builder.Default
    private PaymentProviderType provider = PaymentProviderType.RAZORPAY;

    @Column(name = "provider_event_id", nullable = false, length = 150)
    private String providerEventId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private WebhookProcessingStatus status = WebhookProcessingStatus.ACCEPTED;

    @Column(name = "signature_valid", nullable = false)
    private boolean signatureValid;

    @Column(name = "signature", length = 255)
    private String signature;

    @Convert(converter = com.hyrrapp.modules.billing.security.protection.EncryptedStringConverter.class)
    @Column(name = "raw_payload", columnDefinition = "TEXT")
    private String rawPayload;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private int attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private int maxAttempts = 5;

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "failure_category", length = 64)
    private String failureCategory;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "payment_transaction_id")
    private Long paymentTransactionId;

    @Column(name = "provider_payment_id", length = 150)
    private String providerPaymentId;

    @Column(name = "provider_order_id", length = 150)
    private String providerOrderId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "payload_purged_at")
    private LocalDateTime payloadPurgedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

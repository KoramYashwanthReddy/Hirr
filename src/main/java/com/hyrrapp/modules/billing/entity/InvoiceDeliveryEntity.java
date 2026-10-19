package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_invoice_deliveries",
        indexes = {
                @Index(name = "idx_inv_deliv_invoice", columnList = "invoice_id"),
                @Index(name = "idx_inv_deliv_status", columnList = "delivery_status, next_attempt_at"),
                @Index(name = "idx_inv_deliv_idempotency", columnList = "idempotency_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceDeliveryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_id", nullable = false)
    private Long invoiceId;

    @Column(name = "document_id")
    private Long documentId;

    @Column(name = "recipient_email", nullable = false, length = 150)
    private String recipientEmail;

    @Column(name = "recipient_name", length = 150)
    private String recipientName;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_channel", nullable = false, length = 50)
    @Builder.Default
    private InvoiceDeliveryChannel deliveryChannel = InvoiceDeliveryChannel.EMAIL_LINK;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 50)
    @Builder.Default
    private InvoiceDeliveryStatus deliveryStatus = InvoiceDeliveryStatus.QUEUED;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 3;

    @Column(name = "next_attempt_at")
    private LocalDateTime nextAttemptAt;

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_classification", length = 100)
    @Builder.Default
    private InvoiceDeliveryFailureClassification failureClassification = InvoiceDeliveryFailureClassification.NONE;

    @Column(name = "provider_message_id", length = 150)
    private String providerMessageId;

    @Column(name = "idempotency_key", unique = true, length = 150)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 50)
    @Builder.Default
    private InvoiceDeliveryTriggerType triggerType = InvoiceDeliveryTriggerType.AUTOMATIC;

    @Column(name = "triggered_by", length = 150)
    @Builder.Default
    private String triggeredBy = "SYSTEM";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

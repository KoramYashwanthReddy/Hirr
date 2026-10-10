package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_refunds", indexes = {
        @Index(name = "idx_refund_no", columnList = "refund_no", unique = true),
        @Index(name = "idx_refund_tx_id", columnList = "transaction_id"),
        @Index(name = "idx_refund_status", columnList = "status"),
        @Index(name = "idx_refund_customer", columnList = "customer_id, customer_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefundEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "refund_no", nullable = false, unique = true, length = 100)
    private String refundNo;

    @Column(name = "transaction_id", nullable = false)
    private Long transactionId;

    @Column(name = "transaction_no", length = 100)
    private String transactionNo;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "customer_type", nullable = false, length = 30)
    private PlanAudience customerType;

    @Column(name = "customer_name", length = 150)
    private String customerName;

    @Column(name = "customer_email", length = 150)
    private String customerEmail;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "requested_amount", precision = 12, scale = 2)
    private BigDecimal requestedAmount;

    @Column(name = "refunded_amount", precision = 12, scale = 2)
    private BigDecimal refundedAmount;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "provider_refund_id", length = 100)
    private String providerRefundId;

    @Column(nullable = false, length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private RefundStatus status = RefundStatus.PROCESSING;

    @Column(name = "cancellation_policy", length = 50)
    @Builder.Default
    private String cancellationPolicy = "CANCEL_IMMEDIATELY";

    @Column(name = "admin_notes", length = 1000)
    private String adminNotes;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "requested_by_user_id")
    private Long requestedByUserId;

    @Column(name = "initiated_by", length = 100)
    private String initiatedBy;

    @Column(name = "processed_by", length = 100)
    private String processedBy;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.requestedAt == null) this.requestedAt = LocalDateTime.now();
        if (this.requestedAmount == null) this.requestedAmount = this.amount;
        if (this.refundedAmount == null && this.status == RefundStatus.SUCCEEDED) this.refundedAmount = this.amount;
    }
}

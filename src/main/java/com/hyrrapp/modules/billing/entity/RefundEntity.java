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
        @Index(name = "idx_refund_customer", columnList = "customer_id, customer_type"),
        @Index(name = "idx_refund_account", columnList = "billing_account_id"),
        @Index(name = "uk_refund_transaction_idempotency", columnList = "transaction_id, idempotency_key", unique = true),
        @Index(name = "idx_refund_provider_id", columnList = "provider_refund_id"),
        @Index(name = "idx_refund_sub_id", columnList = "subscription_id"),
        @Index(name = "idx_refund_approval", columnList = "approval_status, status")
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

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "invoice_id")
    private Long invoiceId;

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

    @Column(name = "provider_reference", length = 150)
    private String providerReference;

    @Column(nullable = false, length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private RefundStatus status = RefundStatus.REQUESTED;

    @Column(name = "cancellation_policy", length = 50)
    @Builder.Default
    private String cancellationPolicy = "CANCEL_IMMEDIATELY";

    @Column(name = "admin_notes", length = 1000)
    private String adminNotes;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "failure_category", length = 64)
    private String failureCategory;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", length = 32)
    @Builder.Default
    private RefundApprovalStatus approvalStatus = RefundApprovalStatus.NOT_REQUIRED;

    @Column(name = "approved_by", length = 128)
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "rejected_by", length = 128)
    private String rejectedBy;

    @Column(name = "rejected_at")
    private LocalDateTime rejectedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "reconciliation_status", length = 32)
    private String reconciliationStatus;

    @Column(name = "reconciliation_notes", columnDefinition = "TEXT")
    private String reconciliationNotes;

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

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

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

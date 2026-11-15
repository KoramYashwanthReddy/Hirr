package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "support_refund_requests", indexes = {
        @Index(name = "idx_srr_reference", columnList = "refund_request_reference", unique = true),
        @Index(name = "idx_srr_transaction_id", columnList = "transaction_id"),
        @Index(name = "idx_srr_billing_case_id", columnList = "billing_case_id"),
        @Index(name = "idx_srr_customer_id", columnList = "customer_id"),
        @Index(name = "idx_srr_status", columnList = "status"),
        @Index(name = "idx_srr_category", columnList = "category"),
        @Index(name = "idx_srr_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportRefundRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "refund_request_reference", nullable = false, unique = true, length = 100)
    private String refundRequestReference;

    @Column(name = "transaction_id", nullable = false)
    private Long transactionId;

    @Column(name = "billing_case_id")
    private Long billingCaseId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "customer_type", length = 50)
    @Builder.Default
    private String customerType = "INDIVIDUAL_USER";

    @Column(name = "customer_name", length = 255)
    private String customerName;

    @Column(name = "customer_email", length = 255)
    private String customerEmail;

    @Column(nullable = false, length = 64)
    private String category;

    @Column(name = "customer_reason", columnDefinition = "TEXT")
    private String customerReason;

    @Column(name = "internal_notes", columnDefinition = "TEXT")
    private String internalNotes;

    @Column(name = "requested_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal requestedAmount;

    @Column(name = "approved_amount", precision = 12, scale = 2)
    private BigDecimal approvedAmount;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(nullable = false, length = 40)
    @Builder.Default
    private String status = "SUBMITTED";

    @Column(name = "eligibility_outcome", nullable = false, length = 64)
    @Builder.Default
    private String eligibilityOutcome = "ELIGIBLE_FOR_REVIEW";

    @Column(name = "eligibility_reasons", columnDefinition = "TEXT")
    private String eligibilityReasons;

    @Column(name = "approval_policy_id")
    private Long approvalPolicyId;

    @Column(name = "required_approval_levels", nullable = false)
    @Builder.Default
    private Integer requiredApprovalLevels = 1;

    @Column(name = "current_approval_level", nullable = false)
    @Builder.Default
    private Integer currentApprovalLevel = 0;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "requested_by_user_id", nullable = false, length = 100)
    private String requestedByUserId;

    @Column(name = "requested_by_user_name", length = 150)
    private String requestedByUserName;

    @Column(name = "assigned_specialist_id", length = 100)
    private String assignedSpecialistId;

    @Column(name = "assigned_specialist_name", length = 150)
    private String assignedSpecialistName;

    @Column(name = "financial_refund_id")
    private Long financialRefundId;

    @Column(name = "provider_refund_id", length = 150)
    private String providerRefundId;

    @Column(name = "executed_by", length = 150)
    private String executedBy;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "support_payment_disputes", indexes = {
        @Index(name = "idx_spd_reference", columnList = "dispute_reference", unique = true),
        @Index(name = "idx_spd_transaction_id", columnList = "transaction_id"),
        @Index(name = "idx_spd_billing_case_id", columnList = "billing_case_id"),
        @Index(name = "idx_spd_status", columnList = "status"),
        @Index(name = "idx_spd_category", columnList = "category")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportPaymentDisputeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dispute_reference", nullable = false, unique = true, length = 100)
    private String disputeReference;

    @Column(name = "transaction_id", nullable = false)
    private Long transactionId;

    @Column(name = "billing_case_id")
    private Long billingCaseId;

    @Column(name = "refund_request_id")
    private Long refundRequestId;

    @Column(nullable = false, length = 64)
    private String category;

    @Column(nullable = false, length = 40)
    @Builder.Default
    private String status = "OPEN";

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String priority = "MEDIUM";

    @Column(name = "customer_statement", nullable = false, columnDefinition = "TEXT")
    private String customerStatement;

    @Column(name = "disputed_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal disputedAmount;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "assigned_investigator_id", length = 100)
    private String assignedInvestigatorId;

    @Column(name = "assigned_investigator_name", length = 150)
    private String assignedInvestigatorName;

    @Column(name = "findings_summary", columnDefinition = "TEXT")
    private String findingsSummary;

    @Column(name = "resolution_outcome", length = 64)
    private String resolutionOutcome;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "resolved_by", length = 150)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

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

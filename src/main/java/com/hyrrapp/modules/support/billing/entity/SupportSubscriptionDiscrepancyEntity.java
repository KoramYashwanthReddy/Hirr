package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_subscription_discrepancies", indexes = {
        @Index(name = "idx_ssd_reference", columnList = "discrepancy_reference", unique = true),
        @Index(name = "idx_ssd_reconciliation_id", columnList = "reconciliation_id"),
        @Index(name = "idx_ssd_subscription_id", columnList = "subscription_id"),
        @Index(name = "idx_ssd_category", columnList = "category"),
        @Index(name = "idx_ssd_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportSubscriptionDiscrepancyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "discrepancy_reference", nullable = false, unique = true, length = 100)
    private String discrepancyReference;

    @Column(name = "reconciliation_id")
    private Long reconciliationId;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "billing_case_id")
    private Long billingCaseId;

    @Column(nullable = false, length = 64)
    private String category;

    @Column(nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM"; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(nullable = false, length = 32)
    @Builder.Default
    private String status = "DETECTED"; // DETECTED, UNDER_INVESTIGATION, REMEDIATED, RESOLVED, IGNORED

    @Column(name = "expected_state", nullable = false, columnDefinition = "TEXT")
    private String expectedState;

    @Column(name = "observed_state", nullable = false, columnDefinition = "TEXT")
    private String observedState;

    @Column(name = "recommended_action", columnDefinition = "TEXT")
    private String recommendedAction;

    @Column(name = "remediation_action", length = 64)
    private String remediationAction;

    @Column(name = "remediation_outcome", columnDefinition = "TEXT")
    private String remediationOutcome;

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

package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_subscription_reconciliations", indexes = {
        @Index(name = "idx_ssr_reference", columnList = "reconciliation_reference", unique = true),
        @Index(name = "idx_ssr_subscription_id", columnList = "subscription_id"),
        @Index(name = "idx_ssr_company_id", columnList = "company_id"),
        @Index(name = "idx_ssr_status", columnList = "status"),
        @Index(name = "idx_ssr_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportSubscriptionReconciliationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reconciliation_reference", nullable = false, unique = true, length = 100)
    private String reconciliationReference;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "billing_case_id")
    private Long billingCaseId;

    @Column(name = "reconciliation_mode", nullable = false, length = 40)
    @Builder.Default
    private String reconciliationMode = "INSPECTION"; // INSPECTION, ENTITLEMENT_REFRESH, CONTROLLED_CORRECTION

    @Column(nullable = false, length = 40)
    @Builder.Default
    private String scope = "SUBSCRIPTION"; // SUBSCRIPTION, COMPANY, BILLING_CASE, GLOBAL

    @Column(nullable = false, length = 40)
    @Builder.Default
    private String status = "COMPLETED"; // RUNNING, COMPLETED, FAILED, REMEDIATION_REQUIRED

    @Column(name = "records_inspected", nullable = false)
    @Builder.Default
    private Integer recordsInspected = 1;

    @Column(name = "discrepancies_detected", nullable = false)
    @Builder.Default
    private Integer discrepanciesDetected = 0;

    @Column(name = "discrepancies_resolved", nullable = false)
    @Builder.Default
    private Integer discrepanciesResolved = 0;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "executed_by_id", nullable = false, length = 100)
    private String executedById;

    @Column(name = "executed_by_name", length = 150)
    private String executedByName;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (startedAt == null) startedAt = LocalDateTime.now();
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

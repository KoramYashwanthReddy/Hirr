package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "support_plan_change_requests", indexes = {
        @Index(name = "idx_spcr_reference", columnList = "request_reference", unique = true),
        @Index(name = "idx_spcr_subscription_id", columnList = "subscription_id"),
        @Index(name = "idx_spcr_company_id", columnList = "company_id"),
        @Index(name = "idx_spcr_billing_case_id", columnList = "billing_case_id"),
        @Index(name = "idx_spcr_status", columnList = "status"),
        @Index(name = "idx_spcr_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportPlanChangeRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_reference", nullable = false, unique = true, length = 100)
    private String requestReference;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "billing_case_id")
    private Long billingCaseId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "current_plan_id", nullable = false)
    private Long currentPlanId;

    @Column(name = "current_plan_name", length = 150)
    private String currentPlanName;

    @Column(name = "target_plan_id", nullable = false)
    private Long targetPlanId;

    @Column(name = "target_plan_name", length = 150)
    private String targetPlanName;

    @Column(name = "change_type", nullable = false, length = 40)
    private String changeType; // UPGRADE, DOWNGRADE, LATERAL

    @Column(name = "change_timing", nullable = false, length = 40)
    @Builder.Default
    private String changeTiming = "IMMEDIATE"; // IMMEDIATE, NEXT_BILLING_CYCLE, SCHEDULED

    @Column(nullable = false, length = 40)
    @Builder.Default
    private String status = "REQUESTED"; // REQUESTED, UNDER_REVIEW, AWAITING_APPROVAL, AWAITING_PAYMENT, APPLIED, REJECTED, CANCELLED, FAILED

    @Column(name = "requested_effective_date")
    private LocalDateTime requestedEffectiveDate;

    @Column(name = "proration_amount", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal prorationAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "customer_reason", columnDefinition = "TEXT")
    private String customerReason;

    @Column(name = "support_notes", columnDefinition = "TEXT")
    private String supportNotes;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "requested_by_id", nullable = false, length = 100)
    private String requestedById;

    @Column(name = "requested_by_name", length = 150)
    private String requestedByName;

    @Column(name = "approved_by_id", length = 100)
    private String approvedById;

    @Column(name = "approved_by_name", length = 150)
    private String approvedByName;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "applied_at")
    private LocalDateTime appliedAt;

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

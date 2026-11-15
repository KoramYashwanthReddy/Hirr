package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_case_verifications", indexes = {
        @Index(name = "idx_scv_case_id", columnList = "billing_case_id"),
        @Index(name = "idx_scv_case_ref", columnList = "case_reference"),
        @Index(name = "idx_scv_status", columnList = "verification_status"),
        @Index(name = "idx_scv_submitted_by", columnList = "submitted_by_id"),
        @Index(name = "idx_scv_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportCaseVerificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "verification_reference", nullable = false, unique = true, length = 100)
    private String verificationReference;

    @Column(name = "billing_case_id", nullable = false)
    private Long billingCaseId;

    @Column(name = "case_reference", nullable = false, length = 64)
    private String caseReference;

    @Column(name = "case_category", nullable = false, length = 64)
    private String caseCategory;

    @Column(name = "resolution_summary", nullable = false, columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "resolution_category", length = 64)
    private String resolutionCategory;

    @Column(name = "submitted_by_id", nullable = false, length = 64)
    private String submittedById;

    @Column(name = "submitted_by_name", nullable = false, length = 255)
    private String submittedByName;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @Column(name = "verifying_actor_id", length = 64)
    private String verifyingActorId;

    @Column(name = "verifying_actor_name", length = 255)
    private String verifyingActorName;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "verification_status", nullable = false, length = 40)
    @Builder.Default
    private String verificationStatus = "PENDING"; // PENDING, IN_PROGRESS, VERIFIED, FAILED, REQUIRES_EVIDENCE, BLOCKED

    @Column(name = "verification_outcome", length = 64)
    private String verificationOutcome; // CONFIRMED_SUCCESSFUL, UNVERIFIED_FAILED, REOPENED_FOR_INVESTIGATION

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "related_transaction_id")
    private Long relatedTransactionId;

    @Column(name = "related_refund_id")
    private Long relatedRefundId;

    @Column(name = "related_dispute_id")
    private Long relatedDisputeId;

    @Column(name = "related_subscription_id")
    private Long relatedSubscriptionId;

    @Column(name = "related_reconciliation_id")
    private Long relatedReconciliationId;

    @Column(name = "attempt_number", nullable = false)
    @Builder.Default
    private Integer attemptNumber = 1;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (submittedAt == null) submittedAt = now;
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (attemptNumber == null) attemptNumber = 1;
        if (verificationStatus == null) verificationStatus = "PENDING";
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_resume_operations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hc_resume_op_ref", columnNames = "operation_reference"),
                @UniqueConstraint(name = "uk_hc_resume_op_idem", columnNames = "idempotency_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditResumeOperationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "operation_reference", nullable = false, length = 64)
    private String operationReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 64)
    private ResumeCreditOperationType operationType;

    @Enumerated(EnumType.STRING)
    @Column(name = "feature_type", nullable = false, length = 64)
    private RedeemableFeatureType featureType;

    @Column(name = "feature_code", nullable = false, length = 100)
    private String featureCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_mode", nullable = false, length = 40)
    private ResumeOperationBillingMode billingMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_status", nullable = false, length = 40)
    @Builder.Default
    private ResumeCreditOperationStatus operationStatus = ResumeCreditOperationStatus.INITIATED;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_status", nullable = false, length = 40)
    @Builder.Default
    private ResumeCreditBillingStatus billingStatus = ResumeCreditBillingStatus.QUOTA_RESERVED;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "account_position_id")
    private Long accountPositionId;

    @Column(name = "wallet_reference", length = 64)
    private String walletReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", length = 48)
    private HirrCreditAccountType accountType;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "resume_version_id")
    private Long resumeVersionId;

    @Column(name = "staging_id")
    private Long stagingId;

    @Column(name = "target_job_id")
    private Long targetJobId;

    @Column(name = "processing_job_id")
    private Long processingJobId;

    @Column(name = "processing_job_key", length = 64)
    private String processingJobKey;

    @Column(name = "quota_usage_operation_id")
    private Long quotaUsageOperationId;

    @Column(name = "addon_purchase_id")
    private Long addonPurchaseId;

    @Column(name = "enrichment_operation_id")
    private Long enrichmentOperationId;

    @Column(name = "enrichment_key", length = 64)
    private String enrichmentKey;

    @Column(name = "subscription_plan_code", length = 100)
    private String subscriptionPlanCode;

    @Column(name = "pricing_decision_reference", length = 64)
    private String pricingDecisionReference;

    @Column(name = "pricing_policy_code", length = 64)
    private String pricingPolicyCode;

    @Column(name = "pricing_policy_version")
    private Integer pricingPolicyVersion;

    @Column(name = "credits_required", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal creditsRequired = BigDecimal.ZERO;

    @Column(name = "credits_reserved", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal creditsReserved = BigDecimal.ZERO;

    @Column(name = "credits_consumed", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal creditsConsumed = BigDecimal.ZERO;

    @Column(name = "reservation_id")
    private Long reservationId;

    @Column(name = "reservation_reference", length = 64)
    private String reservationReference;

    @Column(name = "consumption_ledger_tx_id")
    private Long consumptionLedgerTxId;

    @Column(name = "consumption_ledger_tx_ref", length = 64)
    private String consumptionLedgerTxRef;

    @Column(name = "reversal_ledger_tx_id")
    private Long reversalLedgerTxId;

    @Column(name = "reversal_ledger_tx_ref", length = 64)
    private String reversalLedgerTxRef;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 255)
    private String requestFingerprint;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "failure_code", length = 64)
    private String failureCode;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "reconciliation_required", nullable = false)
    @Builder.Default
    private Boolean reconciliationRequired = false;

    @Column(name = "reconciliation_notes", columnDefinition = "TEXT")
    private String reconciliationNotes;

    @Column(name = "initiated_by_user_id", nullable = false)
    private Long initiatedByUserId;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "settled_at")
    private LocalDateTime settledAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


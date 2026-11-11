package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Auditable request entity tracking credit refunds, cancellation adjustments,
 * reservation releases, and spent-credit award reversals (Module 71).
 */
@Entity
@Table(
        name = "hirr_credit_refund_requests",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hc_ref_req_ref", columnNames = {"request_reference"}),
                @UniqueConstraint(name = "uk_hc_ref_req_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_hc_ref_req_acct_status", columnList = "account_position_id, request_status, created_at"),
                @Index(name = "idx_hc_ref_req_comp_status", columnList = "company_id, request_status, created_at"),
                @Index(name = "idx_hc_ref_req_user_status", columnList = "owner_user_id, request_status, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditRefundRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_reference", nullable = false, length = 64)
    private String requestReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_category", nullable = false, length = 48)
    private CreditAdjustmentCategory adjustmentCategory;

    @Column(name = "workflow_type", nullable = false, length = 48)
    private String workflowType;

    @Column(name = "feature_type", length = 64)
    private String featureType;

    @Column(name = "account_position_id", nullable = false)
    private Long accountPositionId;

    @Column(name = "wallet_reference", nullable = false, length = 64)
    private String walletReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    @Builder.Default
    private HirrCreditAccountType accountType = HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "original_operation_reference", length = 64)
    private String originalOperationReference;

    @Column(name = "original_award_reference", length = 64)
    private String originalAwardReference;

    @Column(name = "original_reservation_reference", length = 64)
    private String originalReservationReference;

    @Column(name = "original_ledger_tx_reference", length = 64)
    private String originalLedgerTxReference;

    @Column(name = "business_resource_type", length = 64)
    private String businessResourceType;

    @Column(name = "business_resource_id")
    private Long businessResourceId;

    @Column(name = "original_credit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal originalCreditAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "previously_refunded_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal previouslyRefundedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "requested_credit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal requestedCreditAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "eligible_credit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal eligibleCreditAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "approved_credit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal approvedCreditAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "unspent_reversed_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal unspentReversedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "unrecovered_deficit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal unrecoveredDeficitAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "unused_benefit_ratio", precision = 8, scale = 4)
    private BigDecimal unusedBenefitRatio;

    @Column(name = "benefit_started", nullable = false)
    @Builder.Default
    private Boolean benefitStarted = false;

    @Column(name = "benefit_completed", nullable = false)
    @Builder.Default
    private Boolean benefitCompleted = false;

    @Column(name = "entitlement_revoked", nullable = false)
    @Builder.Default
    private Boolean entitlementRevoked = false;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_mode", nullable = false, length = 48)
    private CreditRefundCalculationMode calculationMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "spent_credit_handling_mode", length = 48)
    private SpentCreditReversalPolicyMode spentCreditHandlingMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "reversal_disposition", length = 64)
    private CreditReversalDisposition reversalDisposition;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_status", nullable = false, length = 48)
    @Builder.Default
    private CreditRefundRequestStatus requestStatus = CreditRefundRequestStatus.REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason_type", nullable = false, length = 64)
    private CreditReversalReasonType reasonType;

    @Column(name = "reason_notes", nullable = false, columnDefinition = "TEXT")
    private String reasonNotes;

    @Column(name = "eligibility_summary", columnDefinition = "TEXT")
    private String eligibilitySummary;

    @Column(name = "failure_code", length = 64)
    private String failureCode;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "approval_required", nullable = false)
    @Builder.Default
    private Boolean approvalRequired = false;

    @Column(name = "requested_by_user_id")
    private Long requestedByUserId;

    @Column(name = "requested_by_role", length = 64)
    private String requestedByRole;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_by_role", length = 64)
    private String reviewedByRole;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "compensating_ledger_tx_reference", length = 64)
    private String compensatingLedgerTxReference;

    @Column(name = "reservation_release_tx_reference", length = 64)
    private String reservationReleaseTxReference;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 255)
    private String requestFingerprint;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}


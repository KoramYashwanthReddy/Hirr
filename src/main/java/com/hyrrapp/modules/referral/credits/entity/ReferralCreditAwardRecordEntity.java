package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_credit_award_records",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_cred_award_ref", columnNames = {"credit_award_reference"}),
                @UniqueConstraint(name = "uk_ref_cred_award_idem", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uk_ref_cred_award_sub_ms", columnNames = {
                        "referral_submission_id", "qualifying_milestone", "source_eligibility_type"
                })
        },
        indexes = {
                @Index(name = "idx_ref_cred_award_comp_state", columnList = "company_id, lifecycle_state"),
                @Index(name = "idx_ref_cred_award_user_state", columnList = "referrer_user_id, lifecycle_state"),
                @Index(name = "idx_ref_cred_award_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_cred_award_payable", columnList = "monetary_payable_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCreditAwardRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "credit_award_reference", nullable = false, length = 64)
    private String creditAwardReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "referrer_user_id", nullable = false)
    private Long referrerUserId;

    @Column(name = "candidate_user_id")
    private Long candidateUserId;

    @Column(name = "account_position_id", nullable = false)
    private Long accountPositionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    @Builder.Default
    private HirrCreditAccountType accountType = HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 64)
    @Builder.Default
    private HirrCreditSourceType sourceType = HirrCreditSourceType.REFERRAL_HIRING_REWARD;

    @Column(name = "source_eligibility_type", nullable = false, length = 64)
    private String sourceEligibilityType;

    @Column(name = "source_eligibility_id")
    private Long sourceEligibilityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "qualifying_milestone", nullable = false, length = 64)
    @Builder.Default
    private RewardMilestone qualifyingMilestone = RewardMilestone.CANDIDATE_HIRED;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_unit_type", nullable = false, length = 32)
    @Builder.Default
    private RewardUnitType rewardUnitType = RewardUnitType.HIRR_CREDITS;

    @Column(name = "credit_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal creditQuantity = BigDecimal.ZERO;

    @Column(name = "available_credit_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal availableCreditQuantity = BigDecimal.ZERO;

    @Column(name = "redeemed_credit_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal redeemedCreditQuantity = BigDecimal.ZERO;

    @Column(name = "reversed_credit_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal reversedCreditQuantity = BigDecimal.ZERO;

    @Column(name = "expired_credit_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal expiredCreditQuantity = BigDecimal.ZERO;

    @Column(name = "unrecovered_credit_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal unrecoveredCreditQuantity = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_state", nullable = false, length = 32)
    @Builder.Default
    private CreditRewardLifecycleState lifecycleState = CreditRewardLifecycleState.PENDING;

    @Column(name = "retention_days", nullable = false)
    @Builder.Default
    private Integer retentionDays = 0;

    @Column(name = "retention_starts_at")
    private LocalDateTime retentionStartsAt;

    @Column(name = "retention_ends_at")
    private LocalDateTime retentionEndsAt;

    @Column(name = "matured_at")
    private LocalDateTime maturedAt;

    @Column(name = "expiration_at")
    private LocalDateTime expirationAt;

    @Column(name = "cancelled_or_reversed_at")
    private LocalDateTime cancelledOrReversedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "reversal_disposition", length = 64)
    private CreditReversalDisposition reversalDisposition;

    @Enumerated(EnumType.STRING)
    @Column(name = "reversal_reason_type", length = 64)
    private CreditReversalReasonType reversalReasonType;

    @Column(name = "reversal_reason_notes", columnDefinition = "TEXT")
    private String reversalReasonNotes;

    @Column(name = "fraud_investigation_open", nullable = false)
    @Builder.Default
    private Boolean fraudInvestigationOpen = false;

    @Column(name = "fraud_confirmed", nullable = false)
    @Builder.Default
    private Boolean fraudConfirmed = false;

    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "policy_reference", length = 64)
    private String policyReference;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Column(name = "monetary_allocation_id")
    private Long monetaryAllocationId;

    @Column(name = "monetary_payable_id")
    private Long monetaryPayableId;

    @Column(name = "monetary_correlation_ref", length = 64)
    private String monetaryCorrelationRef;

    @Column(name = "ledger_transaction_reference", length = 64)
    private String ledgerTransactionReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "eligibility_status", nullable = false, length = 32)
    @Builder.Default
    private CreditAwardEligibilityStatus eligibilityStatus = CreditAwardEligibilityStatus.ELIGIBLE;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 32)
    @Builder.Default
    private CreditRewardApprovalStatus approvalStatus = CreditRewardApprovalStatus.AUTO_APPROVED;

    @Column(name = "approved_by_user_id")
    private Long approvedByUserId;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "eligibility_evaluated_at")
    private LocalDateTime eligibilityEvaluatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "issuance_status", nullable = false, length = 32)
    @Builder.Default
    private CreditAwardIssuanceStatus issuanceStatus = CreditAwardIssuanceStatus.ISSUED;

    @Column(name = "issued_at")
    private LocalDateTime issuedAt;

    @Column(name = "maturation_processed_at")
    private LocalDateTime maturationProcessedAt;

    @Column(name = "expiration_processed_at")
    private LocalDateTime expirationProcessedAt;

    @Column(name = "maturation_tx_reference", length = 64)
    private String maturationTxReference;

    @Column(name = "expiration_tx_reference", length = 64)
    private String expirationTxReference;

    @Column(name = "lifecycle_failure_reason", columnDefinition = "TEXT")
    private String lifecycleFailureReason;

    @Column(name = "lifecycle_attempt_count", nullable = false)
    @Builder.Default
    private Integer lifecycleAttemptCount = 0;

    @Column(name = "source_event_id", length = 128)
    private String sourceEventId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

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


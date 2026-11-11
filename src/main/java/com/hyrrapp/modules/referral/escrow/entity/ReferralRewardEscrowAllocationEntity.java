package com.hyrrapp.modules.referral.escrow.entity;

import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.RewardType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_reward_escrow_allocations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_escrow_alloc_ref", columnNames = {"allocation_reference"}),
                @UniqueConstraint(name = "uk_ref_escrow_alloc_idem", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uk_ref_escrow_alloc_obligation", columnNames = {"company_id", "reward_obligation_reference"})
        },
        indexes = {
                @Index(name = "idx_ref_escrow_alloc_comp", columnList = "company_id"),
                @Index(name = "idx_ref_escrow_alloc_camp", columnList = "campaign_id"),
                @Index(name = "idx_ref_escrow_alloc_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_escrow_alloc_beneficiary", columnList = "beneficiary_user_id"),
                @Index(name = "idx_ref_escrow_alloc_status", columnList = "status"),
                @Index(name = "idx_ref_escrow_alloc_res", columnList = "reservation_id"),
                @Index(name = "idx_ref_escrow_alloc_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRewardEscrowAllocationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "allocation_reference", nullable = false, length = 64)
    private String allocationReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "reward_eligibility_id")
    private Long rewardEligibilityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_type", nullable = false, length = 64)
    @Builder.Default
    private RewardType rewardType = RewardType.HIRING_MILESTONE;

    @Column(name = "beneficiary_user_id", nullable = false)
    private Long beneficiaryUserId;

    @Column(name = "reservation_id")
    private Long reservationId;

    @Column(name = "reservation_reference", length = 64)
    private String reservationReference;

    @Column(name = "reward_obligation_reference", nullable = false, length = 128)
    private String rewardObligationReference;

    @Column(name = "gross_amount", nullable = false, precision = 16, scale = 4)
    private BigDecimal grossAmount;

    @Column(name = "platform_fee_amount", nullable = false, precision = 16, scale = 4)
    @Builder.Default
    private BigDecimal platformFeeAmount = BigDecimal.ZERO;

    @Column(name = "withholding_tax_amount", nullable = false, precision = 16, scale = 4)
    @Builder.Default
    private BigDecimal withholdingTaxAmount = BigDecimal.ZERO;

    @Column(name = "net_payable_amount", nullable = false, precision = 16, scale = 4)
    private BigDecimal netPayableAmount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private EscrowAllocationStatus status = EscrowAllocationStatus.ALLOCATED;

    @Column(name = "bounty_rule_version", nullable = false)
    @Builder.Default
    private Integer bountyRuleVersion = 1;

    @Column(name = "tax_policy_version")
    private Integer taxPolicyVersion;

    @Column(name = "tax_classification_reference", length = 128)
    private String taxClassificationReference;

    @Column(name = "ledger_journal_id")
    private Long ledgerJournalId;

    @Column(name = "ledger_journal_number", length = 64)
    private String ledgerJournalNumber;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "source_event_id", length = 128)
    private String sourceEventId;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "allocation_reason", columnDefinition = "TEXT")
    private String allocationReason;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "allocated_at", nullable = false)
    private LocalDateTime allocatedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onPrePersist() {
        if (this.allocatedAt == null) {
            this.allocatedAt = LocalDateTime.now();
        }
        if (this.platformFeeAmount == null) {
            this.platformFeeAmount = BigDecimal.ZERO;
        }
        if (this.withholdingTaxAmount == null) {
            this.withholdingTaxAmount = BigDecimal.ZERO;
        }
    }
}


package com.hyrrapp.modules.referral.compensation.entity;

import com.hyrrapp.modules.referral.compensation.enums.CompensationImpactDecisionOutcome;
import com.hyrrapp.modules.referral.compensation.enums.CompensationTriggerType;
import com.hyrrapp.modules.referral.compensation.enums.TerminationCompensationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_reward_compensation_records",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_comp_rec_ref", columnNames = {"compensation_reference"}),
                @UniqueConstraint(name = "uk_ref_comp_rec_idem", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uk_ref_comp_rec_term_pay", columnNames = {"early_termination_id", "payable_id"})
        },
        indexes = {
                @Index(name = "idx_ref_comp_rec_comp", columnList = "company_id"),
                @Index(name = "idx_ref_comp_rec_camp", columnList = "campaign_id"),
                @Index(name = "idx_ref_comp_rec_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_comp_rec_beneficiary", columnList = "beneficiary_user_id"),
                @Index(name = "idx_ref_comp_rec_payable", columnList = "payable_id"),
                @Index(name = "idx_ref_comp_rec_alloc", columnList = "allocation_id"),
                @Index(name = "idx_ref_comp_rec_orig_jrn", columnList = "original_journal_id"),
                @Index(name = "idx_ref_comp_rec_comp_jrn", columnList = "compensating_journal_id"),
                @Index(name = "idx_ref_comp_rec_status", columnList = "status"),
                @Index(name = "idx_ref_comp_rec_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRewardCompensationRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "compensation_reference", nullable = false, length = 64)
    private String compensationReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "beneficiary_user_id", nullable = false)
    private Long beneficiaryUserId;

    @Column(name = "early_termination_id")
    private Long earlyTerminationId;

    @Column(name = "recruitment_outcome_id")
    private Long recruitmentOutcomeId;

    @Column(name = "allocation_id")
    private Long allocationId;

    @Column(name = "payable_id")
    private Long payableId;

    @Column(name = "retention_policy_id")
    private Long retentionPolicyId;

    @Column(name = "original_journal_id")
    private Long originalJournalId;

    @Column(name = "original_journal_number", length = 64)
    private String originalJournalNumber;

    @Column(name = "compensating_journal_id")
    private Long compensatingJournalId;

    @Column(name = "compensating_journal_number", length = 64)
    private String compensatingJournalNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 32)
    @Builder.Default
    private CompensationTriggerType triggerType = CompensationTriggerType.EARLY_TERMINATION;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_outcome", nullable = false, length = 32)
    private CompensationImpactDecisionOutcome decisionOutcome;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private TerminationCompensationStatus status = TerminationCompensationStatus.PROCESSED;

    @Column(name = "gross_amount", nullable = false, precision = 16, scale = 4)
    private BigDecimal grossAmount;

    @Column(name = "net_payable_amount", nullable = false, precision = 16, scale = 4)
    private BigDecimal netPayableAmount;

    @Column(name = "tax_withheld_amount", nullable = false, precision = 16, scale = 4)
    @Builder.Default
    private BigDecimal taxWithheldAmount = BigDecimal.ZERO;

    @Column(name = "platform_commission_amount", nullable = false, precision = 16, scale = 4)
    @Builder.Default
    private BigDecimal platformCommissionAmount = BigDecimal.ZERO;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "budget_restored", nullable = false)
    @Builder.Default
    private Boolean budgetRestored = false;

    @Column(name = "restored_budget_amount", precision = 16, scale = 4)
    @Builder.Default
    private BigDecimal restoredBudgetAmount = BigDecimal.ZERO;

    @Column(name = "decision_explanation", columnDefinition = "TEXT")
    private String decisionExplanation;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "processed_by_user_id")
    private Long processedByUserId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "processed_at", nullable = false)
    private LocalDateTime processedAt;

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

    @PrePersist
    protected void onPrePersist() {
        if (this.processedAt == null) {
            this.processedAt = LocalDateTime.now();
        }
        if (this.taxWithheldAmount == null) {
            this.taxWithheldAmount = BigDecimal.ZERO;
        }
        if (this.platformCommissionAmount == null) {
            this.platformCommissionAmount = BigDecimal.ZERO;
        }
        if (this.restoredBudgetAmount == null) {
            this.restoredBudgetAmount = BigDecimal.ZERO;
        }
    }
}


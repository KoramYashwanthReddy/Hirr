package com.hyrrapp.modules.referral.maturation.entity;

import com.hyrrapp.modules.referral.maturation.enums.MaturationRecordStatus;
import com.hyrrapp.modules.referral.maturation.enums.MaturationTriggerSource;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_reward_maturation_records",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_mat_rec_ref", columnNames = {"maturation_reference"}),
                @UniqueConstraint(name = "uk_ref_mat_rec_idem", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uk_ref_mat_rec_payable", columnNames = {"payable_id"})
        },
        indexes = {
                @Index(name = "idx_ref_mat_rec_comp", columnList = "company_id"),
                @Index(name = "idx_ref_mat_rec_camp", columnList = "campaign_id"),
                @Index(name = "idx_ref_mat_rec_payable", columnList = "payable_id"),
                @Index(name = "idx_ref_mat_rec_alloc", columnList = "allocation_id"),
                @Index(name = "idx_ref_mat_rec_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_mat_rec_beneficiary", columnList = "beneficiary_user_id"),
                @Index(name = "idx_ref_mat_rec_status", columnList = "status"),
                @Index(name = "idx_ref_mat_rec_deadline", columnList = "maturation_deadline"),
                @Index(name = "idx_ref_mat_rec_batch", columnList = "batch_execution_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRewardMaturationRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "maturation_reference", nullable = false, length = 64)
    private String maturationReference;

    @Column(name = "payable_id", nullable = false)
    private Long payableId;

    @Column(name = "allocation_id", nullable = false)
    private Long allocationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "beneficiary_user_id", nullable = false)
    private Long beneficiaryUserId;

    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Column(name = "joining_confirmation_id")
    private Long joiningConfirmationId;

    @Column(name = "retention_start_date", nullable = false)
    private LocalDate retentionStartDate;

    @Column(name = "retention_days", nullable = false)
    private Integer retentionDays;

    @Column(name = "maturation_deadline", nullable = false)
    private LocalDateTime maturationDeadline;

    @Column(name = "actual_matured_at")
    private LocalDateTime actualMaturedAt;

    @Column(name = "matured_amount", nullable = false, precision = 16, scale = 4)
    private BigDecimal maturedAmount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private MaturationRecordStatus status = MaturationRecordStatus.MATURED;

    @Column(name = "review_reason", columnDefinition = "TEXT")
    private String reviewReason;

    @Column(name = "ledger_journal_id")
    private Long ledgerJournalId;

    @Column(name = "ledger_journal_number", length = 64)
    private String ledgerJournalNumber;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "batch_execution_id", length = 128)
    private String batchExecutionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "processed_by", nullable = false, length = 64)
    @Builder.Default
    private MaturationTriggerSource processedBy = MaturationTriggerSource.SYSTEM_SCHEDULER;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}


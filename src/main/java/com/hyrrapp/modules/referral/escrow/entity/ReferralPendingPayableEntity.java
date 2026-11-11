package com.hyrrapp.modules.referral.escrow.entity;

import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_pending_payables",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_pend_pay_ref", columnNames = {"payable_reference"}),
                @UniqueConstraint(name = "uk_ref_pend_pay_alloc", columnNames = {"allocation_id"}),
                @UniqueConstraint(name = "uk_ref_pend_pay_obligation", columnNames = {"company_id", "reward_obligation_reference"})
        },
        indexes = {
                @Index(name = "idx_ref_pend_pay_comp", columnList = "company_id"),
                @Index(name = "idx_ref_pend_pay_beneficiary", columnList = "beneficiary_user_id"),
                @Index(name = "idx_ref_pend_pay_status", columnList = "status"),
                @Index(name = "idx_ref_pend_pay_maturation", columnList = "maturation_due_date"),
                @Index(name = "idx_ref_pend_pay_sub", columnList = "referral_submission_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralPendingPayableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payable_reference", nullable = false, length = 64)
    private String payableReference;

    @Column(name = "allocation_id", nullable = false)
    private Long allocationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "beneficiary_user_id", nullable = false)
    private Long beneficiaryUserId;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "reward_obligation_reference", nullable = false, length = 128)
    private String rewardObligationReference;

    @Column(name = "gross_amount", nullable = false, precision = 16, scale = 4)
    private BigDecimal grossAmount;

    @Column(name = "tax_withheld_amount", nullable = false, precision = 16, scale = 4)
    @Builder.Default
    private BigDecimal taxWithheldAmount = BigDecimal.ZERO;

    @Column(name = "net_payable_amount", nullable = false, precision = 16, scale = 4)
    private BigDecimal netPayableAmount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private PendingPayableStatus status = PendingPayableStatus.PENDING_MATURATION;

    @Column(name = "retention_days", nullable = false)
    @Builder.Default
    private Integer retentionDays = 30;

    @Column(name = "maturation_due_date")
    private LocalDateTime maturationDueDate;

    @Column(name = "ledger_journal_id")
    private Long ledgerJournalId;

    @Column(name = "ledger_journal_number", length = 64)
    private String ledgerJournalNumber;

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
        if (this.taxWithheldAmount == null) {
            this.taxWithheldAmount = BigDecimal.ZERO;
        }
        if (this.retentionDays == null) {
            this.retentionDays = 30;
        }
        if (this.maturationDueDate == null && this.retentionDays > 0) {
            this.maturationDueDate = LocalDateTime.now().plusDays(this.retentionDays);
        }
    }
}


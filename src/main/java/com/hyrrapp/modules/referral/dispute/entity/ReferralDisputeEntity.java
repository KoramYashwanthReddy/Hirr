package com.hyrrapp.modules.referral.dispute.entity;

import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus;
import com.hyrrapp.modules.referral.dispute.enums.DisputeCategory;
import com.hyrrapp.modules.referral.dispute.enums.DisputeResolutionOutcome;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_disputes",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_dispute_ref", columnNames = {"dispute_reference"})
        },
        indexes = {
                @Index(name = "idx_ref_dispute_ref", columnList = "dispute_reference"),
                @Index(name = "idx_ref_dispute_sub_id", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_dispute_award_id", columnList = "credit_award_id"),
                @Index(name = "idx_ref_dispute_company", columnList = "company_id"),
                @Index(name = "idx_ref_dispute_submitter", columnList = "submitter_user_id"),
                @Index(name = "idx_ref_dispute_status", columnList = "status"),
                @Index(name = "idx_ref_dispute_assigned", columnList = "assigned_to_user_id"),
                @Index(name = "idx_ref_dispute_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralDisputeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dispute_reference", nullable = false, length = 64)
    private String disputeReference;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "credit_award_id")
    private Long creditAwardId;

    @Column(name = "credit_award_reference", length = 64)
    private String creditAwardReference;

    @Column(name = "wallet_reference", length = 64)
    private String walletReference;

    @Column(name = "account_position_id")
    private Long accountPositionId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "submitter_user_id", nullable = false)
    private Long submitterUserId;

    @Column(name = "submitter_email", length = 150)
    private String submitterEmail;

    @Column(name = "submitter_role", length = 64)
    private String submitterRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "dispute_category", nullable = false, length = 64)
    private DisputeCategory disputeCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private DisputeStatus status = DisputeStatus.SUBMITTED;

    @Column(name = "dispute_reason", nullable = false, columnDefinition = "TEXT")
    private String disputeReason;

    @Column(name = "expected_credits", precision = 16, scale = 2)
    private BigDecimal expectedCredits;

    @Column(name = "actual_credits", precision = 16, scale = 2)
    private BigDecimal actualCredits;

    @Column(name = "assigned_to_user_id")
    private Long assignedToUserId;

    @Column(name = "assigned_to_email", length = 150)
    private String assignedToEmail;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_outcome", length = 64)
    private DisputeResolutionOutcome resolutionOutcome;

    @Column(name = "resolution_rationale", columnDefinition = "TEXT")
    private String resolutionRationale;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "closed_by_user_id")
    private Long closedByUserId;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "reopened_count", nullable = false)
    @Builder.Default
    private Integer reopenedCount = 0;

    @Column(name = "last_reopened_at")
    private LocalDateTime lastReopenedAt;

    @Column(name = "adjustment_required", nullable = false)
    @Builder.Default
    private Boolean adjustmentRequired = false;

    @Column(name = "adjustment_id")
    private Long adjustmentId;

    @Column(name = "adjustment_reference", length = 64)
    private String adjustmentReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_status", length = 32)
    private CreditAdjustmentStatus adjustmentStatus;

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


package com.hyrrapp.modules.referral.hiring.entity;

import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardMilestone;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_hiring_reward_eligibilities",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_ref_hire_rew_milestone",
                        columnNames = {"referral_submission_id", "job_application_id", "qualifying_milestone"}
                )
        },
        indexes = {
                @Index(name = "idx_ref_hire_rew_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_hire_rew_app", columnList = "job_application_id"),
                @Index(name = "idx_ref_hire_rew_company_status", columnList = "company_id, status"),
                @Index(name = "idx_ref_hire_rew_candidate", columnList = "candidate_user_id"),
                @Index(name = "idx_ref_hire_rew_idem", columnList = "idempotency_key"),
                @Index(name = "idx_ref_hire_rew_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralHiringRewardEligibilityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "job_application_id", nullable = false)
    private Long jobApplicationId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "bounty_rule_id")
    private Long bountyRuleId;

    @Column(name = "rule_version", nullable = false)
    @Builder.Default
    private Integer ruleVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "qualifying_milestone", nullable = false, length = 64)
    private HiringRewardMilestone qualifyingMilestone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private HiringRewardEligibilityStatus status = HiringRewardEligibilityStatus.PENDING_VALIDATION;

    @Column(name = "reward_amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal rewardAmount = BigDecimal.ZERO;

    @Column(name = "currency", nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_unit_type", nullable = false, length = 32)
    @Builder.Default
    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType =
            com.hyrrapp.modules.referral.credits.enums.RewardUnitType.HIRR_CREDITS;

    @Column(name = "credit_reward_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal creditRewardQuantity = BigDecimal.ZERO;

    @Column(name = "credit_award_reference", length = 64)
    private String creditAwardReference;

    @Column(name = "credit_lifecycle_state", length = 32)
    private String creditLifecycleState;

    @Column(name = "decision_reason", nullable = false, columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "hiring_verification_id")
    private Long hiringVerificationId;

    @Column(name = "joining_confirmation_id")
    private Long joiningConfirmationId;

    @Column(name = "source_event_id", length = 128)
    private String sourceEventId;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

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


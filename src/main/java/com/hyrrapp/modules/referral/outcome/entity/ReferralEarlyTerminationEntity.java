package com.hyrrapp.modules.referral.outcome.entity;

import com.hyrrapp.modules.referral.outcome.model.OutcomeVerificationStatus;
import com.hyrrapp.modules.referral.outcome.model.ReferralPolicyImpact;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_early_terminations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_early_term_joining", columnNames = {"joining_confirmation_id"})
        },
        indexes = {
                @Index(name = "idx_ref_early_term_app", columnList = "job_application_id"),
                @Index(name = "idx_ref_early_term_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_early_term_comp_status", columnList = "company_id, verification_status"),
                @Index(name = "idx_ref_early_term_idem", columnList = "idempotency_key"),
                @Index(name = "idx_ref_early_term_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralEarlyTerminationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_application_id", nullable = false)
    private Long jobApplicationId;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "joining_confirmation_id", nullable = false)
    private Long joiningConfirmationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "joining_date", nullable = false)
    private LocalDate joiningDate;

    @Column(name = "termination_date", nullable = false)
    private LocalDate terminationDate;

    @Column(name = "days_employed", nullable = false)
    private Integer daysEmployed;

    @Column(name = "required_retention_days", nullable = false)
    @Builder.Default
    private Integer requiredRetentionDays = 90;

    @Column(name = "retention_period_met", nullable = false)
    @Builder.Default
    private Boolean retentionPeriodMet = false;

    @Column(name = "termination_reason_category", nullable = false, length = 64)
    @Builder.Default
    private String terminationReasonCategory = "EARLY_RESIGNATION";

    @Column(name = "termination_details", columnDefinition = "TEXT")
    private String terminationDetails;

    @Column(name = "evidence_reference")
    private String evidenceReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 40)
    @Builder.Default
    private OutcomeVerificationStatus verificationStatus = OutcomeVerificationStatus.REQUIRES_REVIEW;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_policy_impact", nullable = false, length = 64)
    @Builder.Default
    private ReferralPolicyImpact rewardPolicyImpact = ReferralPolicyImpact.RETENTION_FAILED_REVIEW_REQUESTED;

    @Column(name = "reported_by_user_id")
    private Long reportedByUserId;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "idempotency_key", length = 128, unique = true)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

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


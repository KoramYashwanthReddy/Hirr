package com.hyrrapp.modules.referral.outcome.entity;

import com.hyrrapp.modules.referral.outcome.model.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_recruitment_outcomes",
        indexes = {
                @Index(name = "idx_ref_rec_out_app", columnList = "job_application_id"),
                @Index(name = "idx_ref_rec_out_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_rec_out_comp_cat", columnList = "company_id, outcome_category"),
                @Index(name = "idx_ref_rec_out_target", columnList = "target_entity_type, target_entity_id"),
                @Index(name = "idx_ref_rec_out_idem", columnList = "idempotency_key"),
                @Index(name = "idx_ref_rec_out_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRecruitmentOutcomeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_entity_type", nullable = false, length = 32)
    private OutcomeTargetEntityType targetEntityType;

    @Column(name = "target_entity_id", nullable = false)
    private Long targetEntityId;

    @Column(name = "job_application_id", nullable = false)
    private Long jobApplicationId;

    @Column(name = "referral_submission_id")
    private Long referralSubmissionId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome_category", nullable = false, length = 64)
    private OutcomeCategory outcomeCategory;

    @Column(name = "previous_state", nullable = false, length = 64)
    private String previousState;

    @Column(name = "resulting_state", nullable = false, length = 64)
    private String resultingState;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome_source", nullable = false, length = 64)
    @Builder.Default
    private OutcomeSource outcomeSource = OutcomeSource.RECRUITER;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason_category", nullable = false, length = 64)
    @Builder.Default
    private OutcomeReasonCategory reasonCategory = OutcomeReasonCategory.OTHER;

    @Column(name = "reason_details", columnDefinition = "TEXT")
    private String reasonDetails;

    @Column(name = "policy_version", nullable = false, length = 32)
    @Builder.Default
    private String policyVersion = "v1";

    @Column(name = "effective_at", nullable = false)
    @Builder.Default
    private LocalDateTime effectiveAt = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 40)
    @Builder.Default
    private OutcomeVerificationStatus verificationStatus = OutcomeVerificationStatus.VERIFIED;

    @Column(name = "evidence_reference")
    private String evidenceReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "referral_impact_status", nullable = false, length = 64)
    @Builder.Default
    private ReferralPolicyImpact referralImpactStatus = ReferralPolicyImpact.NONE;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "is_correction", nullable = false)
    @Builder.Default
    private Boolean isCorrection = false;

    @Column(name = "corrected_outcome_id")
    private Long correctedOutcomeId;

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


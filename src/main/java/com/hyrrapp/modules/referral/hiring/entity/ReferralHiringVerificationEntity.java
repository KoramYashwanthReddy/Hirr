package com.hyrrapp.modules.referral.hiring.entity;

import com.hyrrapp.modules.referral.hiring.model.HiringVerificationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_hiring_verifications",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_ref_hiring_verif_app",
                        columnNames = {"job_application_id", "offer_id", "offer_version"}
                )
        },
        indexes = {
                @Index(name = "idx_ref_hire_verif_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_hire_verif_app", columnList = "job_application_id"),
                @Index(name = "idx_ref_hire_verif_offer", columnList = "offer_id"),
                @Index(name = "idx_ref_hire_verif_comp_status", columnList = "company_id, status"),
                @Index(name = "idx_ref_hire_verif_candidate", columnList = "candidate_user_id"),
                @Index(name = "idx_ref_hire_verif_idem", columnList = "idempotency_key"),
                @Index(name = "idx_ref_hire_verif_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralHiringVerificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "job_application_id", nullable = false)
    private Long jobApplicationId;

    @Column(name = "offer_id", nullable = false)
    private Long offerId;

    @Column(name = "offer_version", nullable = false)
    @Builder.Default
    private Integer offerVersion = 1;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private HiringVerificationStatus status = HiringVerificationStatus.PENDING_VERIFICATION;

    @Column(name = "decision_reason", nullable = false, columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "evidence_type", nullable = false, length = 64)
    @Builder.Default
    private String evidenceType = "OFFER_LETTER_AND_ACCEPTANCE";

    @Column(name = "evidence_reference")
    private String evidenceReference;

    @Column(name = "verified_by_user_id")
    private Long verifiedByUserId;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "policy_version", nullable = false, length = 32)
    @Builder.Default
    private String policyVersion = "v1";

    @Column(name = "is_superseded", nullable = false)
    @Builder.Default
    private Boolean isSuperseded = false;

    @Column(name = "superseded_by_id")
    private Long supersededById;

    @Column(name = "source_event_id", length = 128)
    private String sourceEventId;

    @Column(name = "idempotency_key", length = 128)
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


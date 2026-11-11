package com.hyrrapp.modules.referral.hiring.entity;

import com.hyrrapp.modules.referral.hiring.model.ConfirmationSource;
import com.hyrrapp.modules.referral.hiring.model.JoiningConfirmationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_joining_confirmations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_ref_joining_conf_app",
                        columnNames = {"job_application_id", "hiring_verification_id"}
                )
        },
        indexes = {
                @Index(name = "idx_ref_join_conf_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_join_conf_app", columnList = "job_application_id"),
                @Index(name = "idx_ref_join_conf_verif", columnList = "hiring_verification_id"),
                @Index(name = "idx_ref_join_conf_comp_status", columnList = "company_id, status"),
                @Index(name = "idx_ref_join_conf_date", columnList = "actual_joining_date"),
                @Index(name = "idx_ref_join_conf_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralJoiningConfirmationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "job_application_id", nullable = false)
    private Long jobApplicationId;

    @Column(name = "hiring_verification_id", nullable = false)
    private Long hiringVerificationId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private JoiningConfirmationStatus status = JoiningConfirmationStatus.CONFIRMED;

    @Enumerated(EnumType.STRING)
    @Column(name = "confirmation_source", nullable = false, length = 64)
    @Builder.Default
    private ConfirmationSource confirmationSource = ConfirmationSource.HIRING_TEAM;

    @Column(name = "actual_joining_date", nullable = false)
    private LocalDate actualJoiningDate;

    @Column(name = "confirmation_notes", columnDefinition = "TEXT")
    private String confirmationNotes;

    @Column(name = "evidence_reference")
    private String evidenceReference;

    @Column(name = "confirmed_by_user_id", nullable = false)
    private Long confirmedByUserId;

    @Column(name = "confirmed_at", nullable = false)
    private LocalDateTime confirmedAt;

    @Column(name = "revocation_reason", columnDefinition = "TEXT")
    private String revocationReason;

    @Column(name = "revoked_by_user_id")
    private Long revokedByUserId;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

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


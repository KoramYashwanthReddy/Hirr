package com.hyrrapp.modules.referral.consent.entity;

import com.hyrrapp.modules.referral.consent.model.EvidenceCategory;
import com.hyrrapp.modules.referral.consent.model.EvidenceSource;
import com.hyrrapp.modules.referral.consent.model.EvidenceVerificationStatus;
import com.hyrrapp.modules.referral.consent.model.RetentionClassification;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_verification_evidences",
        indexes = {
                @Index(name = "idx_ref_verif_evid_app", columnList = "job_application_id"),
                @Index(name = "idx_ref_verif_evid_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_verif_evid_comp", columnList = "company_id"),
                @Index(name = "idx_ref_verif_evid_cand", columnList = "candidate_user_id"),
                @Index(name = "idx_ref_verif_evid_record", columnList = "verification_record_id, verification_record_type"),
                @Index(name = "idx_ref_verif_evid_status", columnList = "verification_status"),
                @Index(name = "idx_ref_verif_evid_cat", columnList = "evidence_category"),
                @Index(name = "idx_ref_verif_evid_idem", columnList = "idempotency_key"),
                @Index(name = "idx_ref_verif_evid_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralVerificationEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_application_id", nullable = false)
    private Long jobApplicationId;

    @Column(name = "referral_submission_id")
    private Long referralSubmissionId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "verification_record_id")
    private Long verificationRecordId;

    @Column(name = "verification_record_type", length = 64)
    private String verificationRecordType;

    @Enumerated(EnumType.STRING)
    @Column(name = "evidence_category", nullable = false, length = 64)
    private EvidenceCategory evidenceCategory;

    @Column(name = "document_reference", nullable = false, length = 500)
    private String documentReference;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = 128)
    private String contentType;

    @Column(name = "file_size_bytes", nullable = false)
    private Long fileSizeBytes;

    @Column(name = "file_checksum_sha256", length = 64)
    private String fileChecksumSha256;

    @Enumerated(EnumType.STRING)
    @Column(name = "evidence_source", nullable = false, length = 64)
    @Builder.Default
    private EvidenceSource evidenceSource = EvidenceSource.CANDIDATE_SUBMISSION;

    @Column(name = "submitted_by_user_id")
    private Long submittedByUserId;

    @Column(name = "submitted_at", nullable = false)
    @Builder.Default
    private LocalDateTime submittedAt = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 40)
    @Builder.Default
    private EvidenceVerificationStatus verificationStatus = EvidenceVerificationStatus.PENDING_REVIEW;

    @Column(name = "review_decision_notes", columnDefinition = "TEXT")
    private String reviewDecisionNotes;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "retention_classification", nullable = false, length = 64)
    @Builder.Default
    private RetentionClassification retentionClassification = RetentionClassification.STANDARD_RECRUITMENT;

    @Column(name = "retention_expires_at")
    private LocalDateTime retentionExpiresAt;

    @Column(name = "is_archived", nullable = false)
    @Builder.Default
    private Boolean isArchived = false;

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


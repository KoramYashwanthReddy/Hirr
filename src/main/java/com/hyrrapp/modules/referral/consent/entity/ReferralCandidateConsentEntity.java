package com.hyrrapp.modules.referral.consent.entity;

import com.hyrrapp.modules.referral.consent.model.CaptureMethod;
import com.hyrrapp.modules.referral.consent.model.ConsentPurpose;
import com.hyrrapp.modules.referral.consent.model.ConsentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_candidate_consents",
        indexes = {
                @Index(name = "idx_ref_cand_consent_user", columnList = "candidate_user_id"),
                @Index(name = "idx_ref_cand_consent_app", columnList = "job_application_id"),
                @Index(name = "idx_ref_cand_consent_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_cand_consent_comp", columnList = "company_id"),
                @Index(name = "idx_ref_cand_consent_purpose", columnList = "consent_purpose"),
                @Index(name = "idx_ref_cand_consent_status", columnList = "consent_status"),
                @Index(name = "idx_ref_cand_consent_idem", columnList = "idempotency_key"),
                @Index(name = "idx_ref_cand_consent_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCandidateConsentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "job_application_id")
    private Long jobApplicationId;

    @Column(name = "referral_submission_id")
    private Long referralSubmissionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "consent_purpose", nullable = false, length = 64)
    private ConsentPurpose consentPurpose;

    @Enumerated(EnumType.STRING)
    @Column(name = "consent_status", nullable = false, length = 32)
    @Builder.Default
    private ConsentStatus consentStatus = ConsentStatus.GRANTED;

    @Column(name = "policy_version", nullable = false, length = 32)
    @Builder.Default
    private String policyVersion = "v1";

    @Column(name = "notice_version", nullable = false, length = 32)
    @Builder.Default
    private String noticeVersion = "v1";

    @Column(name = "presented_text_hash", length = 64)
    private String presentedTextHash;

    @Column(name = "presented_text_snapshot", columnDefinition = "TEXT")
    private String presentedTextSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "capture_method", nullable = false, length = 64)
    @Builder.Default
    private CaptureMethod captureMethod = CaptureMethod.WEB_FORM_AFFIRMATIVE;

    @Column(name = "captured_at", nullable = false)
    @Builder.Default
    private LocalDateTime capturedAt = LocalDateTime.now();

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    @Column(name = "withdrawal_reason", length = 1000)
    private String withdrawalReason;

    @Column(name = "superseded_by_id")
    private Long supersededById;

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


package com.hyrrapp.modules.referral.consent.entity;

import com.hyrrapp.modules.referral.consent.model.DisclosureStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_candidate_disclosures",
        indexes = {
                @Index(name = "idx_ref_cand_disc_user", columnList = "candidate_user_id"),
                @Index(name = "idx_ref_cand_disc_sub", columnList = "referral_submission_id"),
                @Index(name = "idx_ref_cand_disc_app", columnList = "job_application_id"),
                @Index(name = "idx_ref_cand_disc_comp", columnList = "company_id"),
                @Index(name = "idx_ref_cand_disc_status", columnList = "disclosure_status"),
                @Index(name = "idx_ref_cand_disc_idem", columnList = "idempotency_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCandidateDisclosureEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "job_application_id")
    private Long jobApplicationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "referrer_display_name")
    private String referrerDisplayName;

    @Column(name = "campaign_code", length = 64)
    private String campaignCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "disclosure_status", nullable = false, length = 32)
    @Builder.Default
    private DisclosureStatus disclosureStatus = DisclosureStatus.PRESENTED;

    @Column(name = "disclosure_notice_version", nullable = false, length = 32)
    @Builder.Default
    private String disclosureNoticeVersion = "v1";

    @Column(name = "presented_at", nullable = false)
    @Builder.Default
    private LocalDateTime presentedAt = LocalDateTime.now();

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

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


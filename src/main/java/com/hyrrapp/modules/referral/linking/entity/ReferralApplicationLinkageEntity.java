package com.hyrrapp.modules.referral.linking.entity;

import com.hyrrapp.modules.referral.linking.model.LinkageAttributionSource;
import com.hyrrapp.modules.referral.linking.model.LinkageStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_application_linkages",
        indexes = {
                @Index(name = "idx_ral_submission", columnList = "referral_submission_id"),
                @Index(name = "idx_ral_candidate", columnList = "candidate_user_id"),
                @Index(name = "idx_ral_referrer", columnList = "referrer_user_id"),
                @Index(name = "idx_ral_company", columnList = "company_id"),
                @Index(name = "idx_ral_job", columnList = "job_id"),
                @Index(name = "idx_ral_status", columnList = "linkage_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralApplicationLinkageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "linkage_reference", nullable = false, unique = true, length = 64)
    private String linkageReference;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "job_application_id", nullable = false)
    private Long jobApplicationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "referrer_user_id", nullable = false)
    private Long referrerUserId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "attribution_id")
    private Long attributionId;

    @Column(name = "resume_document_id")
    private Long resumeDocumentId;

    @Column(name = "resume_completeness_validation_id")
    private Long resumeCompletenessValidationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "linkage_status", nullable = false, length = 32)
    @Builder.Default
    private LinkageStatus linkageStatus = LinkageStatus.LINKED;

    @Enumerated(EnumType.STRING)
    @Column(name = "attribution_source", nullable = false, length = 64)
    @Builder.Default
    private LinkageAttributionSource attributionSource = LinkageAttributionSource.REFERRAL_SUBMISSION;

    @Column(name = "attribution_timestamp", nullable = false)
    private LocalDateTime attributionTimestamp;

    @Column(name = "is_authoritative", nullable = false)
    @Builder.Default
    private Boolean isAuthoritative = true;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.attributionTimestamp == null) {
            this.attributionTimestamp = now;
        }
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ResumeProcessingIntegrationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_resume_linkages", uniqueConstraints = {
        @UniqueConstraint(name = "uq_rrl_submission_doc_ver", columnNames = {"referral_submission_id", "document_id", "resume_version"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralResumeLinkageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "referral_submission_id", nullable = false)
    private Long referralSubmissionId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "resume_version", nullable = false)
    @Builder.Default
    private Integer resumeVersion = 1;

    @Column(name = "processing_job_id", length = 128)
    private String processingJobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 32)
    @Builder.Default
    private ResumeProcessingIntegrationStatus processingStatus = ResumeProcessingIntegrationStatus.NOT_REQUESTED;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "canonical_skills_count", nullable = false)
    @Builder.Default
    private Integer canonicalSkillsCount = 0;

    @Column(name = "quality_score")
    private Double qualityScore;

    @Column(name = "extracted_skills_summary", columnDefinition = "TEXT")
    private String extractedSkillsSummary;

    @Column(name = "parsed_contact_summary", columnDefinition = "TEXT")
    private String parsedContactSummary;

    @Column(name = "parsed_experience_summary", columnDefinition = "TEXT")
    private String parsedExperienceSummary;

    @Column(name = "parsed_qualifications_summary", columnDefinition = "TEXT")
    private String parsedQualificationsSummary;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "last_processed_at")
    private LocalDateTime lastProcessedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


package com.hyrrapp.modules.referral.completeness.entity;

import com.hyrrapp.modules.referral.completeness.model.CompletenessEligibilityStatus;
import com.hyrrapp.modules.referral.completeness.model.ResumeCompletenessStatus;
import com.hyrrapp.modules.referral.completeness.model.ValidationTriggerSource;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_resume_validations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralResumeValidationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "validation_reference", nullable = false, unique = true, length = 64)
    private String validationReference;

    @Column(name = "referral_submission_id")
    private Long referralSubmissionId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "resume_version", nullable = false)
    @Builder.Default
    private Integer resumeVersion = 1;

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "completeness_status", nullable = false, length = 32)
    @Builder.Default
    private ResumeCompletenessStatus completenessStatus = ResumeCompletenessStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "eligibility_status", nullable = false, length = 32)
    @Builder.Default
    private CompletenessEligibilityStatus eligibilityStatus = CompletenessEligibilityStatus.PENDING;

    @Column(name = "passed_rules_count", nullable = false)
    @Builder.Default
    private Integer passedRulesCount = 0;

    @Column(name = "failed_rules_count", nullable = false)
    @Builder.Default
    private Integer failedRulesCount = 0;

    @Column(name = "warning_rules_count", nullable = false)
    @Builder.Default
    private Integer warningRulesCount = 0;

    @Column(name = "blocking_failures_count", nullable = false)
    @Builder.Default
    private Integer blockingFailuresCount = 0;

    @Column(name = "is_current", nullable = false)
    @Builder.Default
    private Boolean isCurrent = true;

    @Column(name = "is_stale", nullable = false)
    @Builder.Default
    private Boolean isStale = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_source", nullable = false, length = 64)
    @Builder.Default
    private ValidationTriggerSource triggerSource = ValidationTriggerSource.SUBMISSION_PREFLIGHT;

    @Column(name = "evaluated_at", nullable = false)
    private LocalDateTime evaluatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.evaluatedAt == null) {
            this.evaluatedAt = LocalDateTime.now();
        }
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


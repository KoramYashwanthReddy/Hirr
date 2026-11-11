package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_submissions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralSubmissionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "referral_link_id")
    private Long referralLinkId;

    @Column(name = "referrer_user_id", nullable = false)
    private Long referrerUserId;

    @Column(name = "candidate_user_id")
    private Long candidateUserId;

    @Column(name = "candidate_email", nullable = false, length = 150)
    private String candidateEmail;

    @Column(name = "candidate_phone", length = 50)
    private String candidatePhone;

    @Column(name = "candidate_first_name", length = 100)
    private String candidateFirstName;

    @Column(name = "candidate_last_name", length = 100)
    private String candidateLastName;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "job_application_id")
    private Long jobApplicationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "submission_status", nullable = false, length = 50)
    @Builder.Default
    private ReferralStatus submissionStatus = ReferralStatus.SUBMITTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_status", nullable = false, length = 32)
    @Builder.Default
    private com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState lifecycleStatus = com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState.SUBMITTED;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Enumerated(EnumType.STRING)
    @Column(name = "eligibility_status", nullable = false, length = 50)
    @Builder.Default
    private ReferralEligibilityStatus eligibilityStatus = ReferralEligibilityStatus.ELIGIBLE;

    @Column(name = "disqualification_reason", length = 255)
    private String disqualificationReason;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.submittedAt == null) {
            this.submittedAt = LocalDateTime.now();
        }
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


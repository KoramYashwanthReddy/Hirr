package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_campaign_jobs",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_ref_camp_job", columnNames = {"campaign_id", "job_id"})
        },
        indexes = {
                @Index(name = "idx_ref_camp_jobs_comp_camp", columnList = "company_id, campaign_id"),
                @Index(name = "idx_ref_camp_jobs_job", columnList = "job_id"),
                @Index(name = "idx_ref_camp_jobs_comp_job", columnList = "company_id, job_id"),
                @Index(name = "idx_ref_camp_jobs_status", columnList = "company_id, campaign_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignJobEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private ReferralCampaignJobStatus status = ReferralCampaignJobStatus.ACTIVE;

    @Column(name = "display_priority", nullable = false)
    @Builder.Default
    private Integer displayPriority = 0;

    @Column(name = "custom_notes", columnDefinition = "TEXT")
    private String customNotes;

    @Column(name = "last_credit_redemption_ref", length = 64)
    private String lastCreditRedemptionRef;

    @Column(name = "boost_expires_at")
    private LocalDateTime boostExpiresAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", insertable = false, updatable = false)
    private ReferralCampaignEntity campaign;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", insertable = false, updatable = false)
    private JobPosting jobPosting;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.status == null) {
            this.status = ReferralCampaignJobStatus.ACTIVE;
        }
        if (this.displayPriority == null) {
            this.displayPriority = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


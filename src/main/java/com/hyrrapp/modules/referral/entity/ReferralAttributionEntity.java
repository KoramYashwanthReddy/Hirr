package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.AttributionScope;
import com.hyrrapp.modules.referral.model.AttributionSource;
import com.hyrrapp.modules.referral.model.AttributionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_attributions",
        indexes = {
                @Index(name = "idx_ref_attr_token", columnList = "token_id"),
                @Index(name = "idx_ref_attr_company", columnList = "company_id"),
                @Index(name = "idx_ref_attr_campaign", columnList = "campaign_id"),
                @Index(name = "idx_ref_attr_referrer", columnList = "referrer_user_id"),
                @Index(name = "idx_ref_attr_candidate", columnList = "candidate_user_id"),
                @Index(name = "idx_ref_attr_email", columnList = "company_id, candidate_email"),
                @Index(name = "idx_ref_attr_status", columnList = "company_id, status"),
                @Index(name = "idx_ref_attr_job", columnList = "company_id, job_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class ReferralAttributionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "token_id", nullable = false)
    private Long tokenId;

    @Column(name = "referral_link_id")
    private Long referralLinkId;

    @Column(name = "referrer_user_id", nullable = false)
    private Long referrerUserId;

    @Column(name = "candidate_user_id")
    private Long candidateUserId;

    @Column(name = "candidate_email", length = 150)
    private String candidateEmail;

    @Column(name = "job_application_id")
    private Long jobApplicationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "attribution_scope", nullable = false, length = 32)
    @Builder.Default
    private AttributionScope attributionScope = AttributionScope.CAMPAIGN;

    @Enumerated(EnumType.STRING)
    @Column(name = "attribution_source", nullable = false, length = 32)
    @Builder.Default
    private AttributionSource attributionSource = AttributionSource.REFERRAL_LINK_CLICK;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private AttributionStatus status = AttributionStatus.ATTRIBUTED;

    @Column(name = "first_interaction_at", nullable = false)
    private LocalDateTime firstInteractionAt;

    @Column(name = "attributed_at", nullable = false)
    private LocalDateTime attributedAt;

    @Column(name = "application_associated_at")
    private LocalDateTime applicationAssociatedAt;

    @Column(name = "attribution_window_days", nullable = false)
    @Builder.Default
    private Integer attributionWindowDays = 90;

    @Column(name = "cooling_off_period_days", nullable = false)
    @Builder.Default
    private Integer coolingOffPeriodDays = 180;

    @Column(name = "visitor_context_token", length = 128)
    private String visitorContextToken;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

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
        if (this.firstInteractionAt == null) {
            this.firstInteractionAt = now;
        }
        if (this.attributedAt == null) {
            this.attributedAt = now;
        }
        if (this.candidateEmail != null) {
            this.candidateEmail = this.candidateEmail.trim().toLowerCase();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.candidateEmail != null) {
            this.candidateEmail = this.candidateEmail.trim().toLowerCase();
        }
    }

    public boolean isAttributed() {
        return this.status == AttributionStatus.ATTRIBUTED;
    }

    public boolean isExpired() {
        if (this.status == AttributionStatus.EXPIRED) {
            return true;
        }
        if (this.firstInteractionAt != null && this.attributionWindowDays != null) {
            return LocalDateTime.now().isAfter(this.firstInteractionAt.plusDays(this.attributionWindowDays));
        }
        return false;
    }

    public boolean isApplicationAssociated() {
        return this.jobApplicationId != null;
    }
}


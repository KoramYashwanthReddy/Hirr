package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_campaign_lifecycle_history",
        indexes = {
                @Index(name = "idx_ref_camp_hist_campaign", columnList = "campaign_id, transition_timestamp DESC"),
                @Index(name = "idx_ref_camp_hist_company", columnList = "company_id, transition_timestamp DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignLifecycleHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 50)
    private ReferralCampaignStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 50)
    private ReferralCampaignStatus toStatus;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "actor_role", length = 50)
    private String actorRole;

    @Column(name = "transition_reason", columnDefinition = "TEXT")
    private String transitionReason;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "transition_timestamp", nullable = false, updatable = false)
    private LocalDateTime transitionTimestamp;

    @PrePersist
    protected void onCreate() {
        if (this.transitionTimestamp == null) {
            this.transitionTimestamp = LocalDateTime.now();
        }
    }
}


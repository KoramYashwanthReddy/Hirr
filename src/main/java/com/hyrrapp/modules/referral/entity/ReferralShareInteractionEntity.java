package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ShareInteractionOutcome;
import com.hyrrapp.modules.referral.model.SharingChannel;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_share_interactions",
        indexes = {
                @Index(name = "idx_ref_share_token", columnList = "token_id"),
                @Index(name = "idx_ref_share_company", columnList = "company_id"),
                @Index(name = "idx_ref_share_campaign", columnList = "campaign_id"),
                @Index(name = "idx_ref_share_actor", columnList = "actor_user_id"),
                @Index(name = "idx_ref_share_channel_outcome", columnList = "company_id, channel, outcome")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralShareInteractionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_id", nullable = false)
    private Long tokenId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 32)
    private SharingChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 32)
    private ShareInteractionOutcome outcome;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "ip_hash", length = 64)
    private String ipHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}


package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ReferralInteractionOutcome;
import com.hyrrapp.modules.referral.model.ReferralInteractionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_interactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralInteractionEntity {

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

    @Column(name = "attribution_id")
    private Long attributionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "interaction_type", nullable = false, length = 48)
    private ReferralInteractionType interactionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "interaction_outcome", nullable = false, length = 32)
    private ReferralInteractionOutcome interactionOutcome;

    @Column(name = "visitor_context_token", length = 128)
    private String visitorContextToken;

    @Column(name = "ip_hash", length = 64)
    private String ipHash;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}


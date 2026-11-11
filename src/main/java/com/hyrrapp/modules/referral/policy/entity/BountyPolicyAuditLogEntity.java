package com.hyrrapp.modules.referral.policy.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_bounty_policy_audit_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BountyPolicyAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    @Column(name = "policy_version_number")
    private Integer policyVersionNumber;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "performed_by", nullable = false, length = 128)
    private String performedBy;

    @Column(name = "reward_obligation_reference", length = 128)
    private String rewardObligationReference;

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}


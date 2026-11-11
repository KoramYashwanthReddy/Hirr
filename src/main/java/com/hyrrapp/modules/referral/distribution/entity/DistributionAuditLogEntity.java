package com.hyrrapp.modules.referral.distribution.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_distribution_audit_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributionAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "distribution_id")
    private Long distributionId;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "performed_by", nullable = false, length = 128)
    private String performedBy;

    @Column(name = "reward_obligation_reference", length = 128)
    private String rewardObligationReference;

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}


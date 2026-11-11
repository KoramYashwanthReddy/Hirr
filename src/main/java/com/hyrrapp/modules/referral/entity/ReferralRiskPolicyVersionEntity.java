package com.hyrrapp.modules.referral.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_risk_policy_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRiskPolicyVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "version_number", nullable = false)
    @Builder.Default
    private Integer versionNumber = 1;

    @Column(name = "max_permitted_score", nullable = false)
    @Builder.Default
    private Integer maxPermittedScore = 100;

    @Column(name = "low_threshold", nullable = false)
    @Builder.Default
    private Integer lowThreshold = 24;

    @Column(name = "medium_threshold", nullable = false)
    @Builder.Default
    private Integer mediumThreshold = 49;

    @Column(name = "high_threshold", nullable = false)
    @Builder.Default
    private Integer highThreshold = 74;

    @Column(name = "critical_threshold", nullable = false)
    @Builder.Default
    private Integer criticalThreshold = 100;

    @Column(name = "human_review_threshold", nullable = false)
    @Builder.Default
    private Integer humanReviewThreshold = 50;

    @Column(name = "algorithm_version", nullable = false, length = 64)
    @Builder.Default
    private String algorithmVersion = "DETERMINISTIC_WEIGHTED_CLAMP_V1";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PUBLISHED";

    @Column(name = "policy_checksum", length = 64)
    private String policyChecksum;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}


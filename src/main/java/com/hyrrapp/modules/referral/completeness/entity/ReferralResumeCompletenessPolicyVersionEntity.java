package com.hyrrapp.modules.referral.completeness.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_resume_completeness_policy_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralResumeCompletenessPolicyVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "rules_config", nullable = false, columnDefinition = "TEXT")
    private String rulesConfig;

    @Column(name = "change_summary", columnDefinition = "TEXT")
    private String changeSummary;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @PrePersist
    protected void onCreate() {
        if (this.effectiveFrom == null) {
            this.effectiveFrom = LocalDateTime.now();
        }
    }
}


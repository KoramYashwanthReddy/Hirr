package com.hyrrapp.modules.referral.completeness.entity;

import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyScope;
import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_resume_completeness_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralResumeCompletenessPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, unique = true, length = 64)
    private String policyCode;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 32)
    @Builder.Default
    private CompletenessPolicyScope scope = CompletenessPolicyScope.PLATFORM_DEFAULT;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "active_version", nullable = false)
    @Builder.Default
    private Integer activeVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private CompletenessPolicyStatus status = CompletenessPolicyStatus.ACTIVE;

    @Column(name = "rules_config", nullable = false, columnDefinition = "TEXT")
    private String rulesConfig;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


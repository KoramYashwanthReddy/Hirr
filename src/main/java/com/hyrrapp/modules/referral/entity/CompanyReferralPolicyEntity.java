package com.hyrrapp.modules.referral.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "company_referral_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyReferralPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false, unique = true)
    private Long companyId;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Column(name = "cooling_off_period_days", nullable = false)
    @Builder.Default
    private Integer coolingOffPeriodDays = 180;

    @Column(name = "attribution_window_days", nullable = false)
    @Builder.Default
    private Integer attributionWindowDays = 90;

    @Column(name = "probation_period_days", nullable = false)
    @Builder.Default
    private Integer probationPeriodDays = 90;

    @Column(name = "attribution_model", nullable = false, length = 50)
    @Builder.Default
    private String attributionModel = "FIRST_TOUCH";

    @Column(name = "allow_external_sourcers", nullable = false)
    @Builder.Default
    private Boolean allowExternalSourcers = false;

    @Column(name = "require_email_domain_match", nullable = false)
    @Builder.Default
    private Boolean requireEmailDomainMatch = true;

    @Column(name = "max_annual_bounty_payout", precision = 14, scale = 2)
    private BigDecimal maxAnnualBountyPayout;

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


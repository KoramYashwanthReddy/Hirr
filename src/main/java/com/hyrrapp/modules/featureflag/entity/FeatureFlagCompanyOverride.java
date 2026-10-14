package com.hyrrapp.modules.featureflag.entity;

import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "feature_flag_company_overrides",
        indexes = {
                @Index(name = "idx_company_overrides_company", columnList = "company_id"),
                @Index(name = "idx_company_overrides_flag", columnList = "feature_flag_id"),
                @Index(name = "idx_company_overrides_env", columnList = "environment_id"),
                @Index(name = "idx_company_overrides_status", columnList = "status"),
                @Index(name = "idx_company_overrides_lookup", columnList = "company_id, feature_flag_id, environment_id, status"),
                @Index(name = "idx_company_overrides_expires_at", columnList = "expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureFlagCompanyOverride {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "feature_flag_id", nullable = false)
    private FeatureFlag featureFlag;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "environment_id")
    private Environment environment;

    @Enumerated(EnumType.STRING)
    @Column(name = "override_type", nullable = false, length = 30)
    private CompanyOverrideType overrideType;

    @Column(name = "rollout_percentage")
    private Integer rolloutPercentage;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private CompanyOverrideStatus status = CompanyOverrideStatus.ACTIVE;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "reason", length = 500)
    private String reason;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "created_by_id")
    private Long createdById;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoked_by", length = 100)
    private String revokedBy;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (startsAt == null) startsAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    /**
     * Helper to verify if this override is currently effective based on lifecycle and time boundaries.
     */
    public boolean isCurrentlyEffective(Instant now) {
        if (now == null) now = Instant.now();
        if (status == CompanyOverrideStatus.REVOKED || status == CompanyOverrideStatus.DRAFT) {
            return false;
        }
        if (status == CompanyOverrideStatus.EXPIRED) {
            return false;
        }
        // If scheduled, must have reached startsAt
        if (startsAt != null && now.isBefore(startsAt)) {
            return false;
        }
        // If expiration is defined, must not have reached expiresAt
        if (expiresAt != null && !now.isBefore(expiresAt)) {
            return false;
        }
        return true;
    }
}

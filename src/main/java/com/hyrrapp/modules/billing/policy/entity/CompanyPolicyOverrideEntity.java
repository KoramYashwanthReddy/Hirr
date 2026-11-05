package com.hyrrapp.modules.billing.policy.entity;

import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted company policy override entity (Module 30).
 * Allows companies to further restrict or configure optional features permitted by their plan.
 */
@Entity
@Table(
        name = "company_policy_overrides",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_comp_override_feat_cat", columnNames = {"company_id", "feature_key", "policy_category"})
        },
        indexes = {
                @Index(name = "idx_comp_override_company", columnList = "company_id"),
                @Index(name = "idx_comp_override_lookup", columnList = "company_id, feature_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyPolicyOverrideEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "feature_key", nullable = false, length = 100)
    private String featureKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "policy_category", nullable = false, length = 50)
    @Builder.Default
    private PolicyCategory policyCategory = PolicyCategory.COMPANY_POLICY;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private Boolean enabled = true;

    @Column(name = "config_json", columnDefinition = "TEXT")
    private String configJson;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_until")
    private LocalDateTime effectiveUntil;

    @Column(name = "created_by", length = 150)
    private String createdBy;

    @Column(name = "updated_by", length = 150)
    private String updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.effectiveFrom == null) {
            this.effectiveFrom = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


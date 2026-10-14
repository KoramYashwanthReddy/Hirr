package com.hyrrapp.modules.featureflag.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "feature_flags",
        indexes = {
                @Index(name = "idx_feature_flags_key", columnList = "flag_key", unique = true),
                @Index(name = "idx_feature_flags_status", columnList = "status"),
                @Index(name = "idx_feature_flags_category", columnList = "category"),
                @Index(name = "idx_feature_flags_enabled", columnList = "enabled"),
                @Index(name = "idx_feature_flags_updated_at", columnList = "updated_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureFlag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "flag_key", nullable = false, unique = true, length = 100)
    private String flagKey;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    @Column(name = "owner", length = 100)
    private String owner;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private boolean enabled = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private FeatureFlagStatus status = FeatureFlagStatus.DISABLED;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "environment", length = 50)
    @Builder.Default
    private String environment = "Production";

    @Column(name = "targeting_scope", length = 50)
    @Builder.Default
    private String targetingScope = "All Tenants";

    @Column(name = "rollout_percentage")
    @Builder.Default
    private Integer rolloutPercentage = 0;

    @Column(name = "tags", length = 255)
    private String tags;

    @Column(name = "module_name", length = 100)
    private String moduleName;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.version == null) {
            this.version = 0L;
        }
        if (this.environment == null || this.environment.isBlank()) {
            this.environment = "Production";
        }
        if (this.targetingScope == null || this.targetingScope.isBlank()) {
            this.targetingScope = "All Tenants";
        }
        if (this.rolloutPercentage == null) {
            this.rolloutPercentage = 0;
        }
        if (this.status == null) {
            this.status = this.enabled ? FeatureFlagStatus.ACTIVE : FeatureFlagStatus.DISABLED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

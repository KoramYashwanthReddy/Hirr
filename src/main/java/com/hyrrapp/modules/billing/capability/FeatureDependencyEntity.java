package com.hyrrapp.modules.billing.capability;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_feature_dependencies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_feature_dep", columnNames = {"feature_code", "depends_on_feature_code"})
        },
        indexes = {
                @Index(name = "idx_feat_dep_source", columnList = "feature_code, is_active"),
                @Index(name = "idx_feat_dep_target", columnList = "depends_on_feature_code, is_active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureDependencyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feature_code", nullable = false, length = 100)
    private String featureCode;

    @Column(name = "depends_on_feature_code", nullable = false, length = 100)
    private String dependsOnFeatureCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "dependency_type", nullable = false, length = 50)
    @Builder.Default
    private FeatureDependencyType dependencyType = FeatureDependencyType.REQUIRED;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (isActive == null) isActive = true;
        if (dependencyType == null) dependencyType = FeatureDependencyType.REQUIRED;
    }
}

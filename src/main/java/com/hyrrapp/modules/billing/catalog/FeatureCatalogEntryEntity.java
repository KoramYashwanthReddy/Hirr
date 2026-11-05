package com.hyrrapp.modules.billing.catalog;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_feature_catalog",
        indexes = {
                @Index(name = "idx_bfc_feature_key", columnList = "feature_key", unique = true),
                @Index(name = "idx_bfc_category", columnList = "category"),
                @Index(name = "idx_bfc_classification", columnList = "classification"),
                @Index(name = "idx_bfc_audience", columnList = "audience"),
                @Index(name = "idx_bfc_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureCatalogEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feature_key", nullable = false, unique = true, length = 120)
    private String featureKey;

    @Column(name = "display_name", nullable = false, length = 200)
    private String displayName;

    @Column(name = "description", length = 1000)
    private String description;

    @Convert(converter = FeatureCategoryConverter.class)
    @Column(name = "category", nullable = false, length = 60)
    private FeatureCategory category;

    @Convert(converter = FeatureClassificationConverter.class)
    @Column(name = "classification", nullable = false, length = 60)
    private FeatureClassification classification;

    @Enumerated(EnumType.STRING)
    @Column(name = "entitlement_type", nullable = false, length = 40)
    private EntitlementType entitlementType;

    @Convert(converter = FeatureAudienceConverter.class)
    @Column(name = "audience", nullable = false, length = 40)
    private FeatureAudience audience;

    @Column(name = "config_schema_json", columnDefinition = "TEXT")
    private String configSchemaJson;

    @Column(name = "default_config_json", columnDefinition = "TEXT")
    private String defaultConfigJson;

    @Column(name = "supported_plans_json", columnDefinition = "TEXT")
    private String supportedPlansJson;

    @Column(name = "dependencies_json", columnDefinition = "TEXT")
    private String dependenciesJson;

    @Column(name = "incompatibilities_json", columnDefinition = "TEXT")
    private String incompatibilitiesJson;

    @Column(name = "usage_metric_key", length = 100)
    private String usageMetricKey;

    @Column(name = "is_mandatory", nullable = false)
    @Builder.Default
    private Boolean isMandatory = false;

    @Column(name = "schema_version", nullable = false)
    @Builder.Default
    private Integer schemaVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private FeatureStatus status = FeatureStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (isMandatory == null) {
            isMandatory = false;
        }
        if (schemaVersion == null) {
            schemaVersion = 1;
        }
        if (status == null) {
            status = FeatureStatus.ACTIVE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}


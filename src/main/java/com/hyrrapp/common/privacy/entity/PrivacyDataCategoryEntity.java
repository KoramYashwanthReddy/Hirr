package com.hyrrapp.common.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_privacy_data_categories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivacyDataCategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "category_code", length = 60, nullable = false, unique = true)
    private String categoryCode;

    @Column(name = "category_name", length = 120, nullable = false)
    private String categoryName;

    @Column(name = "sensitivity_tier", length = 40, nullable = false)
    private String sensitivityTier; // RESTRICTED_PII, CONFIDENTIAL, INTERNAL, PUBLIC, SPECIAL_CATEGORY

    @Column(name = "retention_duration_days", nullable = false)
    @Builder.Default
    private Integer retentionDurationDays = 365;

    @Column(name = "is_anonymizable", nullable = false)
    @Builder.Default
    private Boolean isAnonymizable = true;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "storage_location", length = 150)
    @Builder.Default
    private String storageLocation = "PostgreSQL / Main DB";

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }
}


package com.hyrrapp.modules.support.analytics.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_analytics_saved_filters")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAnalyticsSavedFilterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "saved_filter_id", nullable = false, unique = true, length = 64)
    private String savedFilterId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "filter_json", nullable = false, columnDefinition = "TEXT")
    private String filterJson;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }
}


package com.hyrrapp.modules.featureflag.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "feature_flag_company_override_history",
        indexes = {
                @Index(name = "idx_override_hist_override_id", columnList = "override_id"),
                @Index(name = "idx_override_hist_created_at", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureFlagCompanyOverrideHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "override_id", nullable = false)
    private FeatureFlagCompanyOverride override;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "feature_flag_id", nullable = false)
    private Long featureFlagId;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Column(name = "previous_status", length = 30)
    private String previousStatus;

    @Column(name = "new_status", length = 30)
    private String newStatus;

    @Column(name = "previous_type", length = 30)
    private String previousType;

    @Column(name = "new_type", length = 30)
    private String newType;

    @Column(name = "details", length = 500)
    private String details;

    @Column(name = "actor", length = 100)
    private String actor;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}

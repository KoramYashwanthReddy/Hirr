package com.hyrrapp.modules.featureflag.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "feature_flag_dependency_history",
        indexes = {
                @Index(name = "idx_dep_history_dependency_id", columnList = "dependency_id"),
                @Index(name = "idx_dep_history_created_at", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureFlagDependencyHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dependency_id", nullable = false)
    private Long dependencyId;

    @Column(name = "dependent_flag_id", nullable = false)
    private Long dependentFlagId;

    @Column(name = "required_flag_id", nullable = false)
    private Long requiredFlagId;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private DependencyStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 30)
    private DependencyStatus newStatus;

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

package com.hyrrapp.governance.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "governance_feature_flags")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceFeatureFlag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "flag_key", nullable = false, unique = true, length = 100)
    private String flagKey;

    @Column(length = 500)
    private String description;

    @Column(nullable = false, length = 50)
    private String category;

    @Column(length = 100)
    private String owner;

    @Builder.Default
    @Column(nullable = false)
    private boolean enabled = false;

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String status = "DISABLED"; // ACTIVE, DISABLED, PILOT, ARCHIVED

    @Version
    @Builder.Default
    @Column(nullable = false)
    private Long version = 0L;

    @Builder.Default
    @Column(length = 50)
    private String environment = "Production";

    @Builder.Default
    @Column(name = "targeting_scope", length = 50)
    private String targetingScope = "All Tenants";

    @Builder.Default
    @Column(name = "rollout_percentage")
    private Integer rolloutPercentage = 0;

    private String tags;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;
}

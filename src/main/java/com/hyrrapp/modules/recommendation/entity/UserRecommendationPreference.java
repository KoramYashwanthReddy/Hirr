package com.hyrrapp.modules.recommendation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent recommendation-specific customization preferences for a user.
 * Stores discovery pace, remote scope, confidence thresholds, and category inclusion/exclusion.
 */
@Entity
@Table(
        name = "user_recommendation_preferences",
        indexes = {
                @Index(name = "idx_user_rec_pref_user_id", columnList = "user_id", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserRecommendationPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "discovery_pace", nullable = false, length = 20)
    @Builder.Default
    private String discoveryPace = "BALANCED";

    @Column(name = "include_remote_outside_country", nullable = false)
    @Builder.Default
    private Boolean includeRemoteOutsideCountry = false;

    @Column(name = "notify_on_high_confidence_match", nullable = false)
    @Builder.Default
    private Boolean notifyOnHighConfidenceMatch = true;

    @Column(name = "min_match_score_threshold", nullable = false)
    @Builder.Default
    private Integer minMatchScoreThreshold = 70;

    @Column(name = "preferred_job_types", length = 500)
    private String preferredJobTypes;

    @Column(name = "preferred_locations", length = 500)
    private String preferredLocations;

    @Column(name = "excluded_categories", length = 500)
    private String excludedCategories;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.discoveryPace == null) {
            this.discoveryPace = "BALANCED";
        }
        if (this.includeRemoteOutsideCountry == null) {
            this.includeRemoteOutsideCountry = false;
        }
        if (this.notifyOnHighConfidenceMatch == null) {
            this.notifyOnHighConfidenceMatch = true;
        }
        if (this.minMatchScoreThreshold == null) {
            this.minMatchScoreThreshold = 70;
        }
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

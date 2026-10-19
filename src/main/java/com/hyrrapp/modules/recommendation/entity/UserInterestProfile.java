package com.hyrrapp.modules.recommendation.entity;

import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Persistent behavioral intent and summarized interest profile entity.
 * Stores primary/secondary behavioral intents, confidence, and top affinity vectors.
 */
@Entity
@Table(
        name = "user_interest_profiles",
        indexes = {
                @Index(name = "idx_user_int_prof_user", columnList = "user_id", unique = true),
                @Index(name = "idx_user_int_prof_intent", columnList = "primary_intent"),
                @Index(name = "idx_user_int_prof_calc", columnList = "last_calculated_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserInterestProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_intent", nullable = false, length = 50)
    private BehavioralIntent primaryIntent;

    @Enumerated(EnumType.STRING)
    @Column(name = "secondary_intent", length = 50)
    private BehavioralIntent secondaryIntent;

    @Column(name = "intent_confidence", nullable = false)
    @Builder.Default
    private Integer intentConfidence = 50;

    @Column(name = "intent_explanation", length = 500)
    private String intentExplanation;

    @Column(name = "top_skills", length = 1000)
    private String topSkills;

    @Column(name = "top_job_titles", length = 1000)
    private String topJobTitles;

    @Column(name = "top_industries", length = 1000)
    private String topIndustries;

    @Column(name = "top_locations", length = 1000)
    private String topLocations;

    @Column(name = "top_categories", length = 1000)
    private String topCategories;

    @Column(name = "dimensions_json", columnDefinition = "TEXT")
    private String dimensionsJson;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "profile_version", nullable = false)
    @Builder.Default
    private Long profileVersion = 1L;

    @Column(name = "last_calculated_at", nullable = false)
    private LocalDateTime lastCalculatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<UserInterestDimension> dimensions = new ArrayList<>();

    @PrePersist
    public void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.lastCalculatedAt == null) {
            this.lastCalculatedAt = now;
        }
        if (this.profileVersion == null) {
            this.profileVersion = 1L;
        }
        if (this.intentConfidence == null) {
            this.intentConfidence = 50;
        }
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public void addDimension(UserInterestDimension dimension) {
        dimensions.add(dimension);
        dimension.setProfile(this);
    }

    public void clearDimensions() {
        dimensions.clear();
    }
}

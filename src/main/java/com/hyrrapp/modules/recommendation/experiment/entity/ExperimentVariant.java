package com.hyrrapp.modules.recommendation.experiment.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Variant entity representing an experimental condition / ranking configuration.
 */
@Entity
@Table(
        name = "recommendation_experiment_variants",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_rec_exp_variant", columnNames = {"experiment_id", "variant_key"})
        },
        indexes = {
                @Index(name = "idx_rec_var_exp_active", columnList = "experiment_id, active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExperimentVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "experiment_id", nullable = false)
    @JsonIgnore
    private RecommendationExperiment experiment;

    @Column(name = "variant_key", nullable = false, length = 50)
    private String variantKey;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "is_control", nullable = false)
    @Builder.Default
    private Boolean isControl = false;

    @Column(name = "traffic_allocation", nullable = false)
    @Builder.Default
    private Double trafficAllocation = 50.0;

    @Column(name = "ranking_strategy", length = 100)
    @Builder.Default
    private String rankingStrategy = "BALANCED";

    @Column(name = "freshness_weight")
    private Double freshnessWeight;

    @Column(name = "preference_weight")
    private Double preferenceWeight;

    @Column(name = "min_score_threshold")
    private Double minScoreThreshold;

    @Column(name = "custom_weights_json", columnDefinition = "TEXT")
    private String customWeightsJson;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

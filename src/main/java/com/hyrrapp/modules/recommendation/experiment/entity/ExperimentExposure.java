package com.hyrrapp.modules.recommendation.experiment.entity;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Concrete record of experiment exposure.
 * Essential separation: assignment != exposure.
 */
@Entity
@Table(
        name = "recommendation_experiment_exposures",
        indexes = {
                @Index(name = "idx_rec_exp_exposures_exp_var", columnList = "experiment_id, variant_id"),
                @Index(name = "idx_rec_exp_exposures_unit", columnList = "unit_id"),
                @Index(name = "idx_rec_exp_exposures_tracking", columnList = "tracking_id"),
                @Index(name = "idx_rec_exp_exposures_created", columnList = "exposed_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExperimentExposure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "experiment_id", nullable = false)
    private Long experimentId;

    @Column(name = "variant_id", nullable = false)
    private Long variantId;

    @Column(name = "unit_id", nullable = false, length = 100)
    private String unitId;

    @Column(name = "tracking_id", length = 100)
    private String trackingId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private RecommendationCategory category;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "position")
    private Integer position;

    @Column(name = "ranking_version", length = 50)
    private String rankingVersion;

    @Column(name = "exposed_at", nullable = false, updatable = false)
    private LocalDateTime exposedAt;

    @PrePersist
    protected void onCreate() {
        if (this.exposedAt == null) {
            this.exposedAt = LocalDateTime.now();
        }
    }
}

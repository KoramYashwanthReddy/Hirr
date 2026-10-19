package com.hyrrapp.modules.recommendation.experiment.entity;

import com.hyrrapp.modules.recommendation.experiment.model.ExperimentalUnitType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable/durable record of unit assignment to an experiment variant.
 * Enforces zero drift and deterministic user experience throughout an experiment.
 */
@Entity
@Table(
        name = "recommendation_experiment_assignments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_rec_assignment", columnNames = {"experiment_id", "unit_id"})
        },
        indexes = {
                @Index(name = "idx_rec_asgn_exp_var", columnList = "experiment_id, variant_id"),
                @Index(name = "idx_rec_asgn_unit", columnList = "unit_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExperimentAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "experiment_id", nullable = false)
    private Long experimentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_type", nullable = false, length = 30)
    private ExperimentalUnitType unitType;

    @Column(name = "unit_id", nullable = false, length = 100)
    private String unitId;

    @Column(name = "variant_id", nullable = false)
    private Long variantId;

    @Column(name = "variant_key", nullable = false, length = 50)
    private String variantKey;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private LocalDateTime assignedAt;

    @PrePersist
    protected void onCreate() {
        if (this.assignedAt == null) {
            this.assignedAt = LocalDateTime.now();
        }
    }
}

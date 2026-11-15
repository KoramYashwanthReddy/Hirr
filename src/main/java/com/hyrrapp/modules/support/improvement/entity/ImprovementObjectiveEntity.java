package com.hyrrapp.modules.support.improvement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "qip_objectives")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImprovementObjectiveEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "objective_id", nullable = false, unique = true, length = 64)
    private String objectiveId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", referencedColumnName = "plan_id", nullable = false)
    private ImprovementPlanEntity plan;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "dimension", length = 64)
    private String dimension;

    @Column(name = "measurement_source", nullable = false, length = 64)
    private String measurementSource; // MODULE_88_QUALITY_SCORECARD, MODULE_89_CSAT_AVERAGE, etc.

    @Column(name = "measurement_unit", nullable = false, length = 32)
    @Builder.Default
    private String measurementUnit = "%";

    @Column(name = "measurement_direction", nullable = false, length = 32)
    @Builder.Default
    private String measurementDirection = "INCREASE"; // INCREASE, DECREASE, MAINTAIN_RANGE, PROCESS_COMPLETION

    @Column(name = "baseline_value", precision = 10, scale = 2)
    private BigDecimal baselineValue;

    @Column(name = "target_value", precision = 10, scale = 2)
    private BigDecimal targetValue;

    @Column(name = "current_value", precision = 10, scale = 2)
    private BigDecimal currentValue;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "NOT_STARTED"; // NOT_STARTED, IN_PROGRESS, ACHIEVED, NOT_ACHIEVED

    @Column(name = "verification_method", length = 128)
    private String verificationMethod;

    @Column(name = "outcome", length = 32)
    private String outcome;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}


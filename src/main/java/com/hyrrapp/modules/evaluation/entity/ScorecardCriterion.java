package com.hyrrapp.modules.evaluation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "scorecard_criteria",
        indexes = {
                @Index(name = "idx_scorecard_criteria_scorecard_id", columnList = "scorecard_id"),
                @Index(name = "idx_scorecard_criteria_order", columnList = "scorecard_id, sequence_order")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScorecardCriterion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scorecard_id", nullable = false)
    private Scorecard scorecard;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private CompetencyCategory category;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", length = 2000)
    private String description;

    @Column(name = "rating_scale_min", nullable = false)
    @Builder.Default
    private Integer ratingScaleMin = 1;

    @Column(name = "rating_scale_max", nullable = false)
    @Builder.Default
    private Integer ratingScaleMax = 5;

    @Column(name = "evaluation_guidance", columnDefinition = "TEXT")
    private String evaluationGuidance;

    @Column(name = "is_required", nullable = false)
    @Builder.Default
    private Boolean isRequired = true;

    @Column(name = "requires_written_evidence", nullable = false)
    @Builder.Default
    private Boolean requiresWrittenEvidence = false;

    @Column(name = "min_evidence_length", nullable = false)
    @Builder.Default
    private Integer minEvidenceLength = 0;

    @Column(name = "sequence_order", nullable = false)
    @Builder.Default
    private Integer sequenceOrder = 0;

    @Column(name = "weight", nullable = false, precision = 3, scale = 2)
    @Builder.Default
    private BigDecimal weight = new BigDecimal("1.00");

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.ratingScaleMin == null) {
            this.ratingScaleMin = 1;
        }
        if (this.ratingScaleMax == null) {
            this.ratingScaleMax = 5;
        }
        if (this.isRequired == null) {
            this.isRequired = true;
        }
        if (this.requiresWrittenEvidence == null) {
            this.requiresWrittenEvidence = false;
        }
        if (this.minEvidenceLength == null) {
            this.minEvidenceLength = 0;
        }
        if (this.sequenceOrder == null) {
            this.sequenceOrder = 0;
        }
        if (this.weight == null) {
            this.weight = new BigDecimal("1.00");
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


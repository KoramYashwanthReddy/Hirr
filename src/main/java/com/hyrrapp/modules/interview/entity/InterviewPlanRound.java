package com.hyrrapp.modules.interview.entity;

import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "interview_plan_rounds",
        indexes = {
                @Index(name = "idx_plan_rounds_plan_id", columnList = "plan_id"),
                @Index(name = "idx_plan_rounds_order", columnList = "plan_id, sequence_order")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewPlanRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private InterviewPlan plan;

    @Column(name = "plan_id", insertable = false, updatable = false)
    private Long planId;

    public Long getPlanId() {
        if (this.planId != null) {
            return this.planId;
        }
        return this.plan != null ? this.plan.getId() : null;
    }

    @Column(name = "round_name", nullable = false, length = 100)
    private String roundName;

    @Enumerated(EnumType.STRING)
    @Column(name = "round_type", nullable = false, length = 30)
    private InterviewRoundType roundType;

    @Column(name = "sequence_order", nullable = false)
    private Integer sequenceOrder;

    @Column(name = "expected_duration_minutes", nullable = false)
    @Builder.Default
    private Integer expectedDurationMinutes = 60;

    @Column(name = "is_required", nullable = false)
    @Builder.Default
    private Boolean isRequired = true;

    @Column(name = "objective", length = 1000)
    private String objective;

    @Column(name = "evaluation_template_key", length = 100)
    private String evaluationTemplateKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.isRequired == null) {
            this.isRequired = true;
        }
        if (this.expectedDurationMinutes == null) {
            this.expectedDurationMinutes = 60;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}


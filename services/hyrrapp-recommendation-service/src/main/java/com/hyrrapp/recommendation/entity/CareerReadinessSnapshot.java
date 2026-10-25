package com.hyrrapp.recommendation.entity;

import com.hyrrapp.recommendation.enums.ReadinessLevel;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "career_readiness_snapshots")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerReadinessSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "target_role", length = 150)
    private String targetRole;

    @Column(name = "readiness_score", nullable = false)
    private Double readinessScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "readiness_level", nullable = false, length = 50)
    private ReadinessLevel readinessLevel;

    @Column(name = "required_skills_coverage")
    private Double requiredSkillsCoverage;

    @Column(name = "preferred_skills_coverage")
    private Double preferredSkillsCoverage;

    @Column(name = "matched_skills_count", nullable = false)
    @Builder.Default
    private int matchedSkillsCount = 0;

    @Column(name = "missing_skills_count", nullable = false)
    @Builder.Default
    private int missingSkillsCount = 0;

    @Column(name = "partial_skills_count", nullable = false)
    @Builder.Default
    private int partialSkillsCount = 0;

    @Column(name = "algorithm_version", nullable = false, length = 50)
    @Builder.Default
    private String algorithmVersion = "v2.1-deterministic";

    @Column(name = "explanation", columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "calculated_at", nullable = false, updatable = false)
    private LocalDateTime calculatedAt;

    @PrePersist
    protected void onCreate() {
        if (calculatedAt == null) calculatedAt = LocalDateTime.now();
    }
}

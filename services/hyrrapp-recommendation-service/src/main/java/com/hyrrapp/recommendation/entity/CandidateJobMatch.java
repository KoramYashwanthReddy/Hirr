package com.hyrrapp.recommendation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "candidate_job_matches",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cjm_candidate_job", columnNames = {"candidate_id", "job_id"})
        },
        indexes = {
                @Index(name = "idx_cjm_candidate_score", columnList = "candidate_id, compatibility_score"),
                @Index(name = "idx_cjm_job_score", columnList = "job_id, compatibility_score")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateJobMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "compatibility_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal compatibilityScore;

    @Column(name = "compatibility_level", nullable = false, length = 50)
    private String compatibilityLevel;

    @Column(name = "required_skills_coverage", precision = 5, scale = 2)
    private BigDecimal requiredSkillsCoverage;

    @Column(name = "preferred_skills_coverage", precision = 5, scale = 2)
    private BigDecimal preferredSkillsCoverage;

    @Column(name = "matched_skills_count", nullable = false)
    @Builder.Default
    private Integer matchedSkillsCount = 0;

    @Column(name = "missing_skills_count", nullable = false)
    @Builder.Default
    private Integer missingSkillsCount = 0;

    @Column(name = "explanation", columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "calculated_at", nullable = false)
    private LocalDateTime calculatedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.calculatedAt = now;
        this.updatedAt = now;
        if (this.matchedSkillsCount == null) this.matchedSkillsCount = 0;
        if (this.missingSkillsCount == null) this.missingSkillsCount = 0;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

package com.hyrrapp.modules.recommendation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent representation of operational recommendation configuration.
 * Supports both global platform configuration (companyId == null) and
 * tenant-specific company overrides (companyId != null).
 */
@Entity
@Table(
        name = "recommendation_configs",
        indexes = {
                @Index(name = "idx_rec_configs_company", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "engine_enabled", nullable = false)
    @Builder.Default
    private Boolean engineEnabled = true;

    @Column(name = "jobs_enabled", nullable = false)
    @Builder.Default
    private Boolean jobsEnabled = true;

    @Column(name = "similar_jobs_enabled", nullable = false)
    @Builder.Default
    private Boolean similarJobsEnabled = true;

    @Column(name = "companies_enabled", nullable = false)
    @Builder.Default
    private Boolean companiesEnabled = true;

    @Column(name = "people_enabled", nullable = false)
    @Builder.Default
    private Boolean peopleEnabled = true;

    @Column(name = "candidates_enabled", nullable = false)
    @Builder.Default
    private Boolean candidatesEnabled = true;

    @Column(name = "skills_enabled", nullable = false)
    @Builder.Default
    private Boolean skillsEnabled = true;

    @Column(name = "career_growth_enabled", nullable = false)
    @Builder.Default
    private Boolean careerGrowthEnabled = true;

    @Column(name = "hiring_actions_enabled", nullable = false)
    @Builder.Default
    private Boolean hiringActionsEnabled = true;

    @Column(name = "interview_prep_enabled", nullable = false)
    @Builder.Default
    private Boolean interviewPrepEnabled = true;

    @Column(name = "default_page_size", nullable = false)
    @Builder.Default
    private Integer defaultPageSize = 20;

    @Column(name = "max_page_size", nullable = false)
    @Builder.Default
    private Integer maxPageSize = 50;

    @Column(name = "min_match_score", nullable = false)
    @Builder.Default
    private Integer minMatchScore = 0;

    @Column(name = "cache_ttl_minutes", nullable = false)
    @Builder.Default
    private Integer cacheTtlMinutes = 60;

    @Column(name = "refresh_interval_hours", nullable = false)
    @Builder.Default
    private Integer refreshIntervalHours = 24;

    @Column(name = "updated_by", length = 150)
    private String updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

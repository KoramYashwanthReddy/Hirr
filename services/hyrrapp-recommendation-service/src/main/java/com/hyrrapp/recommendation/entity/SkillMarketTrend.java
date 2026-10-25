package com.hyrrapp.recommendation.entity;

import com.hyrrapp.recommendation.enums.DemandLevel;
import com.hyrrapp.recommendation.enums.SkillCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "skill_market_trends", uniqueConstraints = {
        @UniqueConstraint(name = "uk_smt_norm", columnNames = {"normalized_name"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillMarketTrend {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "skill_name", nullable = false, unique = true, length = 100)
    private String skillName;

    @Column(name = "normalized_name", nullable = false, unique = true, length = 100)
    private String normalizedName;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    @Builder.Default
    private SkillCategory category = SkillCategory.TECHNICAL;

    @Column(name = "demand_score", nullable = false)
    @Builder.Default
    private int demandScore = 50;

    @Column(name = "job_postings_count", nullable = false)
    @Builder.Default
    private int jobPostingsCount = 0;

    @Column(name = "growth_rate_percentage")
    @Builder.Default
    private Double growthRatePercentage = 0.0;

    @Enumerated(EnumType.STRING)
    @Column(name = "demand_level", nullable = false, length = 30)
    @Builder.Default
    private DemandLevel demandLevel = DemandLevel.MEDIUM;

    @Column(name = "co_occurring_skills", length = 1000)
    private String coOccurringSkills;

    @Column(name = "last_updated_at", nullable = false)
    private LocalDateTime lastUpdatedAt;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        lastUpdatedAt = LocalDateTime.now();
    }
}

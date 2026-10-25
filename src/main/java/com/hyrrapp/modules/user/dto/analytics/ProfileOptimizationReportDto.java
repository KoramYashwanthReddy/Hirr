package com.hyrrapp.modules.user.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileOptimizationReportDto {

    private Long userId;
    private String entitlementTier; // FREE, PRO, PREMIUM
    private int qualityScore; // 0 - 100
    private String qualityGrade; // A+, A, B, C, NEEDS_WORK
    private SectionRichnessAnalysis headlineAnalysis;
    private SectionRichnessAnalysis summaryAnalysis;
    private SectionRichnessAnalysis experienceAnalysis;
    private SectionRichnessAnalysis skillsAnalysis;
    private SectionRichnessAnalysis resumeAnalysis;
    private List<OptimizationRecommendationDto> recommendations;
    private String upgradePrompt; // null if Premium, else guidance on unlocked advanced features

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SectionRichnessAnalysis {
        private String sectionName;
        private int richnessScore; // 0 - 100
        private String status; // OPTIMAL, GOOD, IMPROVEMENT_NEEDED
        private String metricsSummary;
        private String feedback;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptimizationRecommendationDto {
        private String code;
        private String category; // HEADLINE, SUMMARY, EXPERIENCE, SKILLS, RESUME, CERTIFICATION, EDUCATION, PREFERENCES
        private String title;
        private String description;
        private String suggestedAction;
        private String actionUrl;
        private String priority; // HIGH, MEDIUM, LOW
        private String requiredEntitlement; // PROFILE_OPTIMIZATION_BASIC, PROFILE_OPTIMIZATION_ADVANCED
        private String status; // PENDING, ADDRESSED, DISMISSED
        private int potentialScoreGain;
        private boolean isGated; // true if requires higher tier than user's current plan
    }
}

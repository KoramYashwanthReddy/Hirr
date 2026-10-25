package com.hyrrapp.modules.user.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterDiscoveryAnalyticsDto {
    private long totalDiscoverableCandidates;
    private long totalPublicProfiles;
    private long totalCandidatesWithResume;
    private long totalActivelyLooking;

    private List<SkillDistributionItem> topSkills;
    private Map<String, Long> experienceBrackets;
    private Map<String, Long> locationDistribution;
    private Map<String, Long> completionDistribution;
    private boolean anonymityThresholdApplied;
    private int minimumGroupThreshold; // e.g. 3

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SkillDistributionItem {
        private String skillName;
        private long candidateCount;
        private double percentage;
    }
}

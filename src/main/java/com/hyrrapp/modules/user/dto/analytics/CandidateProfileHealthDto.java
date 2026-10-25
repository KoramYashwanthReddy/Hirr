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
public class CandidateProfileHealthDto {
    private Long userId;
    private int overallHealthScore; // 0 - 100
    private int completionPercentage; // 0 - 100
    private String healthRating; // EXCELLENT, GOOD, NEEDS_ATTENTION, INCOMPLETE
    private String discoverabilityStatus; // OPTIMAL, SEARCHABLE, RESTRICTED, HIDDEN
    private boolean discoverable;
    private boolean hasResume;
    private String visibilityMode; // PUBLIC, RECRUITER_ONLY, PRIVATE
    private boolean contactSharingEnabled;

    private List<SectionHealthItem> sectionHealth;
    private List<ActionableRecommendation> recommendations;
    private Map<String, Integer> inventoryCounts;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SectionHealthItem {
        private String sectionKey;
        private String sectionName;
        private int earnedScore;
        private int maxScore;
        private int completenessPercentage;
        private boolean completed;
        private String status; // COMPLETE, PARTIAL, MISSING
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActionableRecommendation {
        private String sectionKey;
        private String title;
        private String description;
        private String priority; // HIGH, MEDIUM, LOW
        private String actionUrl;
        private int potentialPoints;
    }
}

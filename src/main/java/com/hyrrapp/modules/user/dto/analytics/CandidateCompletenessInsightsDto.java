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
public class CandidateCompletenessInsightsDto {

    private Long userId;
    private int completionPercentage;
    private String healthRating; // EXCELLENT, GOOD, NEEDS_ATTENTION, INCOMPLETE
    private String strengthTier; // ALL_STAR, EXPERT, INTERMEDIATE, BEGINNER
    private String discoverabilityStatus; // OPTIMAL, SEARCHABLE, RESTRICTED, HIDDEN
    private boolean isDiscoverable;
    private int completedSectionsCount;
    private int totalSectionsCount;
    private List<SectionCompletenessDetail> sectionDetails;
    private List<PrioritizedSectionImprovement> prioritizedImprovements;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SectionCompletenessDetail {
        private String sectionKey;
        private String sectionName;
        private int earnedScore;
        private int maxScore;
        private int percentage;
        private boolean completed;
        private String status; // COMPLETE, PARTIAL, MISSING
        private String description;
        private String fieldsStatus;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PrioritizedSectionImprovement {
        private String sectionKey;
        private String title;
        private String description;
        private String priority; // HIGH, MEDIUM, LOW
        private String actionUrl;
        private int potentialPoints;
    }
}

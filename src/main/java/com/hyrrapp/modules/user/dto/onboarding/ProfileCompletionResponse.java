package com.hyrrapp.modules.user.dto.onboarding;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileCompletionResponse {

    private int totalPercentage;
    private boolean foundationCompleted;
    private List<SectionScore> sections;
    private List<MissingSection> missingSections;

    public int getPercentage() {
        return totalPercentage;
    }

    public boolean isFoundationComplete() {
        return foundationCompleted;
    }

    public int getCompletedSections() {
        return sections != null ? (int) sections.stream().filter(SectionScore::isCompleted).count() : 0;
    }

    public int getApplicableSections() {
        return sections != null ? sections.size() : 0;
    }

    public String getProfileStrength() {
        if (totalPercentage >= 85) return "ALL_STAR";
        if (totalPercentage >= 70) return "EXPERT";
        if (totalPercentage >= 50) return "INTERMEDIATE";
        return "BEGINNER";
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SectionScore {
        private String key;
        private String name;
        private int weight;
        private int earnedScore;
        private boolean completed;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MissingSection {
        private String key;
        private String code;
        private String title;
        private String description;
        private String priority;
        private String action;
        private String actionUrl;
        private String tab;
        private int potentialPoints;
    }
}

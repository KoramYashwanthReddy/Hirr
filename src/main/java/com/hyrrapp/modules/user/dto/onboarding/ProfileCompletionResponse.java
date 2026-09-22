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
        private String title;
        private String actionUrl;
        private String tab;
        private int potentialPoints;
    }
}

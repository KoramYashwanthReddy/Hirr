package com.hyrrapp.modules.search.personalization.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SearchPreferencesDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchPreferencesDto implements Serializable {
        private Long id;
        private Long userId;
        private Long tenantId;
        @Builder.Default
        private boolean personalizationEnabled = true;

        @Builder.Default
        private List<String> preferredLocations = new ArrayList<>();
        private boolean remoteOnly;
        @Builder.Default
        private Double locationBoostWeight = 0.25;

        @Builder.Default
        private List<String> preferredEmploymentTypes = new ArrayList<>();
        @Builder.Default
        private Double employmentBoostWeight = 0.20;

        @Builder.Default
        private Double minExperienceYears = 0.0;
        @Builder.Default
        private Double maxExperienceYears = 30.0;
        @Builder.Default
        private Double experienceBoostWeight = 0.20;

        @Builder.Default
        private List<String> preferredSkills = new ArrayList<>();
        @Builder.Default
        private List<String> requiredSkills = new ArrayList<>();
        @Builder.Default
        private Double skillBoostWeight = 0.35;

        @Builder.Default
        private List<String> preferredIndustries = new ArrayList<>();
        @Builder.Default
        private List<String> preferredDepartments = new ArrayList<>();
        @Builder.Default
        private Double industryBoostWeight = 0.15;

        @Builder.Default
        private String defaultSort = "relevance";
        @Builder.Default
        private Integer defaultPageSize = 20;
        @Builder.Default
        private String defaultDomain = "JOB";
        @Builder.Default
        private boolean filterSidebarDefaultOpen = true;
        @Builder.Default
        private boolean compactCardView = false;

        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdatePreferenceCategoryRequest implements Serializable {
        private String category;
        private List<String> preferredLocations;
        private Boolean remoteOnly;
        private Double locationBoostWeight;
        private List<String> preferredEmploymentTypes;
        private Double employmentBoostWeight;
        private Double minExperienceYears;
        private Double maxExperienceYears;
        private Double experienceBoostWeight;
        private List<String> preferredSkills;
        private List<String> requiredSkills;
        private Double skillBoostWeight;
        private List<String> preferredIndustries;
        private List<String> preferredDepartments;
        private Double industryBoostWeight;
        private String defaultSort;
        private Integer defaultPageSize;
        private String defaultDomain;
        private Boolean filterSidebarDefaultOpen;
        private Boolean compactCardView;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class PersonalizationPreviewDto implements Serializable {
        private boolean personalizationEnabled;
        private double baselineRelevanceScore;
        private double personalizationBoost;
        private double effectiveRelevanceScore;
        @Builder.Default
        private List<String> appliedReasons = new ArrayList<>();
        @Builder.Default
        private List<String> suppressedPreferences = new ArrayList<>();
        @Builder.Default
        private List<String> activePreferenceCategories = new ArrayList<>();
        private String precedenceSummary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class EffectivePreferencesDto implements Serializable {
        private boolean personalizationEnabled;
        private SearchPreferencesDto preferences;
        @Builder.Default
        private List<String> activeCategories = new ArrayList<>();
        @Builder.Default
        private List<String> overriddenByQueryFilters = new ArrayList<>();
        @Builder.Default
        private List<String> precedenceExplanations = new ArrayList<>();
    }
}


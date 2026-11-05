package com.hyrrapp.search.personalization.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Transfer Object for user search personalization preferences (Module 71).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SearchPreferencesDto implements Serializable {

    private Long id;
    private Long userId;
    private Long tenantId;
    @Builder.Default
    private boolean personalizationEnabled = true;

    // Category A: Location Preferences
    @Builder.Default
    private List<String> preferredLocations = new ArrayList<>();
    private boolean remoteOnly;
    @Builder.Default
    private Double locationBoostWeight = 0.25;

    // Category B: Employment Preferences
    @Builder.Default
    private List<String> preferredEmploymentTypes = new ArrayList<>();
    @Builder.Default
    private Double employmentBoostWeight = 0.20;

    // Category C: Experience Preferences
    @Builder.Default
    private Double minExperienceYears = 0.0;
    @Builder.Default
    private Double maxExperienceYears = 30.0;
    @Builder.Default
    private Double experienceBoostWeight = 0.20;

    // Category D: Skill Preferences
    @Builder.Default
    private List<String> preferredSkills = new ArrayList<>();
    @Builder.Default
    private List<String> requiredSkills = new ArrayList<>();
    @Builder.Default
    private Double skillBoostWeight = 0.35;

    // Category E: Industry and Department Preferences
    @Builder.Default
    private List<String> preferredIndustries = new ArrayList<>();
    @Builder.Default
    private List<String> preferredDepartments = new ArrayList<>();
    @Builder.Default
    private Double industryBoostWeight = 0.15;

    // Category F: Search Presentation Preferences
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


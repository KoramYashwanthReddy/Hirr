package com.hyrrapp.search.personalization.dto;

import com.hyrrapp.search.personalization.model.PreferenceCategory;
import lombok.*;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Request payload for updating a specific preference category (Module 71).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePreferenceCategoryRequest implements Serializable {
    private PreferenceCategory category;
    
    // Category A (Location)
    private List<String> preferredLocations;
    private Boolean remoteOnly;
    private Double locationBoostWeight;

    // Category B (Employment)
    private List<String> preferredEmploymentTypes;
    private Double employmentBoostWeight;

    // Category C (Experience)
    private Double minExperienceYears;
    private Double maxExperienceYears;
    private Double experienceBoostWeight;

    // Category D (Skills)
    private List<String> preferredSkills;
    private List<String> requiredSkills;
    private Double skillBoostWeight;

    // Category E (Industry)
    private List<String> preferredIndustries;
    private List<String> preferredDepartments;
    private Double industryBoostWeight;

    // Category F (Presentation)
    private String defaultSort;
    private Integer defaultPageSize;
    private String defaultDomain;
    private Boolean filterSidebarDefaultOpen;
    private Boolean compactCardView;
}


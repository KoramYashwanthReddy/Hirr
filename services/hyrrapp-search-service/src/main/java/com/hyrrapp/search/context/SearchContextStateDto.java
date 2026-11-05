package com.hyrrapp.search.context;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.naturallanguage.ExperienceConditionDto;
import lombok.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Structured state representing active search context in a session (Module 64).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SearchContextStateDto {

    private String sessionId;
    private Integer contextVersion;
    private SearchEntityType domain;

    @Builder.Default
    private List<String> skills = new ArrayList<>();

    @Builder.Default
    private List<String> jobTitles = new ArrayList<>();

    @Builder.Default
    private List<String> locations = new ArrayList<>();

    @Builder.Default
    private List<String> excludedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> excludedLocations = new ArrayList<>();

    private ExperienceConditionDto experience;
    private String workMode;
    private String employmentType;
    private String company;
    private String seniority;

    private String rawQuery;
    private String compiledBooleanQuery;
    private ContextRefinementOperation lastOperation;

    @Builder.Default
    private Map<String, String> activeFilters = new HashMap<>();

    @Builder.Default
    private Map<String, String> userPreferences = new HashMap<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime expiresAt;
}


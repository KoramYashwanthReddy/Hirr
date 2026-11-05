package com.hyrrapp.search.personalization.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Preview DTO demonstrating how search preferences affect a search query or result item (Module 71).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PersonalizationPreviewDto implements Serializable {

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


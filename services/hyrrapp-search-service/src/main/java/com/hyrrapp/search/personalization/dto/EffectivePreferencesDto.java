package com.hyrrapp.search.personalization.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO representing resolved effective preferences for the current search context (Module 71).
 * Shows which saved preferences are active, which are overridden by explicit query criteria,
 * and the conflict resolution decisions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EffectivePreferencesDto implements Serializable {

    private boolean personalizationEnabled;
    private SearchPreferencesDto preferences;

    @Builder.Default
    private List<String> activeCategories = new ArrayList<>();

    @Builder.Default
    private List<String> overriddenByQueryFilters = new ArrayList<>();

    @Builder.Default
    private List<String> precedenceExplanations = new ArrayList<>();
}


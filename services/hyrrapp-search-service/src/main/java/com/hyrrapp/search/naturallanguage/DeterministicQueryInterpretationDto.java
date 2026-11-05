package com.hyrrapp.search.naturallanguage;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.document.SearchEntityType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Validated structured representation of a natural language query interpretation (Module 62).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DeterministicQueryInterpretationDto {

    private String originalQuery;
    private String normalizedQuery;
    private SearchEntityType searchDomain;
    private SearchIntentType searchIntent;
    private InterpretationConfidenceState confidenceState;

    private List<String> extractedSkills;
    private List<String> extractedJobTitles;
    private List<String> extractedLocations;
    private ExperienceConditionDto extractedExperience;
    private String extractedWorkMode;
    private String extractedEducation;
    private String extractedSeniority;

    private String compiledBooleanExpression;
    private String userExplanationSummary;

    private boolean requiresClarification;
    private String clarificationPrompt;
    private List<String> diagnosticRulesApplied;
}


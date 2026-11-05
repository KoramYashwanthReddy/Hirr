package com.hyrrapp.search.context;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.document.SearchEntityType;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Preview and explanation response for contextual query interpretation (Module 64).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ContextualPreviewDto {

    private String sessionId;
    private Integer contextVersion;
    private SearchEntityType domain;
    private ContextRefinementOperation detectedOperation;
    private boolean refinement;

    private boolean requiresClarification;
    private String clarificationPrompt;
    private ContextConflictType conflictType;

    @Builder.Default
    private List<String> retainedConditions = new ArrayList<>();

    @Builder.Default
    private List<String> addedConditions = new ArrayList<>();

    @Builder.Default
    private List<String> removedConditions = new ArrayList<>();

    @Builder.Default
    private List<String> modifiedConditions = new ArrayList<>();

    private String compiledBooleanQuery;
    private String humanReadableSummary;
    private SearchContextStateDto updatedContext;

    @Builder.Default
    private List<String> validationMessages = new ArrayList<>();
}


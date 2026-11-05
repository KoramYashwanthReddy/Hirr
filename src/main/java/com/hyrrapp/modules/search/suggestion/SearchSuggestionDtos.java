package com.hyrrapp.modules.search.suggestion;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Data Transfer Objects for HUSP Module 76 — Intelligent Search Suggestions and Query Assistance.
 */
public class SearchSuggestionDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchSuggestionItemDto implements Serializable {
        private String id;
        private String text;
        private String displayText;
        private SuggestionCategory category;
        private SuggestionMatchType matchType;
        private String highlight;
        private String replacementText;
        private Integer cursorOffset;
        private double score;
        private Map<String, Object> metadata;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchSuggestionResponse implements Serializable {
        private String query;
        private String category;
        private List<SearchSuggestionItemDto> suggestions;
        private List<QueryCorrectionDto> corrections;
        private BooleanAssistanceResponse booleanAssistance;
        private NlpAssistanceResponse nlpPreview;
        private int totalMatches;
        private long durationMs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class QueryCorrectionDto implements Serializable {
        private String originalToken;
        private String suggestedCorrection;
        private String correctionType; // e.g. "SPELLING", "RANGE_INVERSION", "SYNTAX_CLOSURE"
        private String explanation;
        private String suggestedFullQuery;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BooleanAssistanceRequest implements Serializable {
        private String query;
        private Integer cursorPosition;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class BooleanAssistanceResponse implements Serializable {
        private String query;
        private boolean isValid;
        private String syntaxError;
        private List<String> nextExpectedTokens;
        private List<String> suggestedOperators;
        private String normalizedQuery;
        private int unclosedParentheses;
        private boolean unclosedQuotes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NlpAssistanceRequest implements Serializable {
        private String query;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class NlpAssistanceResponse implements Serializable {
        private String rawQuery;
        private boolean isNaturalLanguage;
        private String detectedIntent;
        private String extractedTitle;
        private List<String> extractedSkills;
        private Integer minExperience;
        private Integer maxExperience;
        private String extractedLocation;
        private String extractedEmploymentType;
        private String suggestedStructuredQuery;
        private double confidence;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContextualSuggestionRequest implements Serializable {
        private String domain;
        private String currentQuery;
        private List<String> selectedSkills;
        private String selectedLocation;
        private String selectedJobTitle;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ContextualSuggestionResponse implements Serializable {
        private String domain;
        private List<SearchSuggestionItemDto> suggestedSkills;
        private List<SearchSuggestionItemDto> suggestedFilters;
        private List<SearchSuggestionItemDto> relatedJobTitles;
    }
}


package com.hyrrapp.modules.search.highlight;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Data Transfer Objects for HUSP Module 77 — Advanced Search Result Highlighting and Snippet Optimization.
 */
public class SearchHighlightDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class HighlightSegmentDto implements Serializable {
        private String text;
        private boolean matched;
        private HighlightMatchType matchType;
        private String term;
        private String field;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchResultSnippetDto implements Serializable {
        private String field;
        private String snippetText;
        private String snippetHtml;
        private List<HighlightSegmentDto> segments;
        private int matchCount;
        private int startOffset;
        private int endOffset;
        private int snippetIndex;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class HighlightEvidenceDto implements Serializable {
        private String resultId;
        private List<String> matchedKeywords;
        private List<String> matchedPhrases;
        private List<String> matchedSkills;
        private List<String> matchedTitles;
        private List<String> matchedLocations;
        private List<SearchResultSnippetDto> snippets;
        private Map<String, List<String>> fieldMatches;
        private int totalMatchCount;
        private String evidenceSummary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HighlightRequest implements Serializable {
        private String query;
        @Builder.Default
        private String domain = "CANDIDATE";
        private String resultId;
        private Map<String, Object> fields;
        @Builder.Default
        private Integer maxSnippets = 2;
        @Builder.Default
        private Integer maxSnippetLength = 140;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HighlightBatchRequest implements Serializable {
        private String query;
        @Builder.Default
        private String domain = "CANDIDATE";
        private List<Map<String, Object>> items;
        @Builder.Default
        private Integer maxSnippets = 2;
        @Builder.Default
        private Integer maxSnippetLength = 140;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class HighlightBatchResponse implements Serializable {
        private String query;
        private String domain;
        private List<HighlightEvidenceDto> items;
        private int totalItems;
        private long durationMs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchHighlightConfig implements Serializable {
        @Builder.Default
        private int maxSnippetLength = 140;
        @Builder.Default
        private int maxSnippetsPerField = 2;
        @Builder.Default
        private String preTag = "<mark class=\"srch-hl\">";
        @Builder.Default
        private String postTag = "</mark>";
        private List<String> highlightFields;
        private boolean exactPhraseEnabled;
        private boolean booleanAware;
        private boolean fieldAuthorizationEnforced;
    }
}


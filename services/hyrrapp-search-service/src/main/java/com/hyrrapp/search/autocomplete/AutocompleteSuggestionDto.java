package com.hyrrapp.search.autocomplete;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Minimal, stable suggestion DTO for HUSP Autocomplete and Typeahead (Module 32).
 *
 * <p>Never exposes private candidate attributes, raw OpenSearch metadata, database entities,
 * internal ranking breakdowns, or sensitive document details.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AutocompleteSuggestionDto {

    /**
     * Authoritative numeric entity identifier within its domain.
     */
    private String id;

    /**
     * Globally unique canonical identifier (e.g. "job:201", "company:301", "candidate:101", "document:401").
     */
    private String canonicalId;

    /**
     * Verified search domain/entity type code (e.g. "job", "company", "candidate", "document").
     */
    private String domain;

    /**
     * Sanitized primary display label (e.g. Job Title, Company Name, Candidate Full Name, Document Title).
     */
    private String label;

    /**
     * Optional secondary subtitle (e.g. Company Name for Jobs, Industry for Companies,
     * Headline for Candidates, Category for Documents).
     */
    private String secondaryLabel;

    /**
     * Canonical frontend navigation target (e.g. "/jobs/201", "/companies/301", "/candidates/101", "/documents/401").
     */
    private String navigationPath;

    /**
     * Classified match quality type.
     */
    private SuggestionMatchType matchType;

    /**
     * Bounded suggestion relevance score.
     */
    private Double score;
}

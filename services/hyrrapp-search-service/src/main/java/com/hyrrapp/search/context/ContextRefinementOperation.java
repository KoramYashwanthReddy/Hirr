package com.hyrrapp.search.context;

/**
 * Deterministic contextual refinement operations for search query interpretation (Module 64).
 */
public enum ContextRefinementOperation {
    INITIAL_SEARCH("New search query establishing context"),
    ADD("Add a skill, term, or condition to current context"),
    REMOVE("Remove a specific matching condition from current context"),
    EXCLUDE("Exclude matching criteria using NOT condition"),
    REPLACE("Replace an existing condition with an updated one"),
    NARROW("Restrict search results with higher specificity or additional criteria"),
    BROADEN("Expand search results with alternative or additional conditions"),
    FILTER("Apply or update a specific faceted filter (location, workMode, etc.)"),
    CLEAR_FILTER("Remove a specific filter while preserving search criteria"),
    RESET("Clear all previous search context and start fresh"),
    RESTORE("Restore a previous search context version from session history");

    private final String description;

    ContextRefinementOperation(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}


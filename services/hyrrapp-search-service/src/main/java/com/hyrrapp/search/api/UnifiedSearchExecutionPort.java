package com.hyrrapp.search.api;

/**
 * Clean execution boundary for the HUSP Unified Search API (Module 18).
 * Decouples HTTP transport and request validation from downstream query processing modules (Modules 19-24).
 */
public interface UnifiedSearchExecutionPort {

    /**
     * Executes a validated search request against the active search execution backend.
     *
     * @param criteria server-validated search criteria and security context
     * @return typed public search response
     * @throws SearchExecutionUnavailableException if the execution engine or requested domain retrieval is not ready
     */
    UnifiedSearchResponse execute(ValidatedSearchCriteria criteria);

    /**
     * Indicates whether the search execution engine is currently available.
     */
    boolean isAvailable();
}


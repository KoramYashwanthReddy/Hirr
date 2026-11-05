package com.hyrrapp.search.context;

import com.hyrrapp.search.dto.GlobalSearchResponse;
import com.hyrrapp.search.security.SearchPrincipal;

import java.util.Optional;

/**
 * Service interface for Context-Aware Search Query Understanding and Interpretation (Module 64).
 */
public interface SearchContextService {

    /**
     * Interprets an incoming query or refinement against active session context without executing search.
     */
    ContextualPreviewDto interpret(ContextualInterpretationRequest request, SearchPrincipal principal);

    /**
     * Interprets and executes the contextual search query, returning unified ranked results.
     */
    GlobalSearchResponse execute(ContextualInterpretationRequest request, SearchPrincipal principal);

    /**
     * Retrieves active search context for the given session.
     */
    Optional<SearchContextStateDto> getActiveContext(String sessionId, SearchPrincipal principal);

    /**
     * Explicitly resets active search context for a session.
     */
    SearchContextStateDto resetContext(String sessionId, SearchPrincipal principal);

    /**
     * Restores search context to a previous version from session snapshots.
     */
    ContextualPreviewDto restoreContext(String sessionId, Integer targetVersion, SearchPrincipal principal);

    /**
     * Removes an individual condition from the active search context.
     */
    ContextualPreviewDto removeCondition(String sessionId, String conditionType, String conditionValue, SearchPrincipal principal);
}


package com.hyrrapp.search.interpretation;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;

import java.util.Collection;

/**
 * Service contract for HUSP Query Interpretation, Synonym Expansion, and Typographical Recovery (Module 21).
 */
public interface SearchQueryInterpreter {

    /**
     * Interprets a validated and normalized search query for the target entity types,
     * preserving the original normalized query while generating bounded synonym and typo-recovery alternatives.
     */
    InterpretedSearchQuery interpret(
            NormalizedSearchQuery normalizedQuery,
            Collection<SearchEntityType> requestedEntities
    );
}


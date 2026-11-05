package com.hyrrapp.search.normalization;

/**
 * Service contract for deterministic search query normalization and lexical analysis (Module 19).
 */
public interface SearchQueryNormalizer {

    /**
     * Transforms raw or request-validated query input into a deterministic {@link NormalizedSearchQuery}.
     *
     * @param rawQuery the incoming query text (may be null, blank, or untrusted)
     * @return immutable {@link NormalizedSearchQuery} describing the normalized text, tokens, and outcome
     */
    NormalizedSearchQuery normalize(String rawQuery);
}


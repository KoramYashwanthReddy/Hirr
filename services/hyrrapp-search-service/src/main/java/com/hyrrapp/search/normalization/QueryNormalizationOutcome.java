package com.hyrrapp.search.normalization;

/**
 * Deterministic classification of a search query normalization execution (Module 19).
 */
public enum QueryNormalizationOutcome {

    /**
     * Input was already in canonical normalized form and produced one or more searchable tokens.
     */
    UNCHANGED,

    /**
     * Input required canonical transformation (Unicode NFC, whitespace collapsing, invisible char stripping,
     * or punctuation normalization) and produced one or more searchable tokens.
     */
    NORMALIZED,

    /**
     * Input was null, blank, invisible-only, or punctuation-only and produced zero searchable tokens.
     */
    EMPTY_AFTER_NORMALIZATION,

    /**
     * Input exceeded configured character length or lexical token count limits.
     */
    REJECTED_LIMIT_EXCEEDED
}


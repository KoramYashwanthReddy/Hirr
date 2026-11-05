package com.hyrrapp.search.api;

import java.util.Locale;

/**
 * Approved filter operators for the HUSP Unified Search API (Module 18).
 * Arbitrary OpenSearch DSL operators, scripts, and regex operators are strictly prohibited.
 */
public enum SearchFilterOperator {
    EQ,
    IN,
    GTE,
    LTE;

    public static SearchFilterOperator fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Filter operator must not be blank");
        }
        try {
            return SearchFilterOperator.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unsupported filter operator: '" + raw + "'. Allowed operators: EQ, IN, GTE, LTE");
        }
    }
}


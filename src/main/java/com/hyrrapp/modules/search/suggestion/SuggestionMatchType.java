package com.hyrrapp.modules.search.suggestion;

/**
 * Match type qualification for ranked search suggestions (HUSP Module 76).
 */
public enum SuggestionMatchType {
    EXACT,
    PREFIX,
    SYNONYM,
    CORRECTION,
    CONTEXTUAL,
    HISTORY
}


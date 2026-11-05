package com.hyrrapp.search.zeroresult;

/**
 * Categorization of deterministic recovery recommendations in Search Service (HUSP Module 78).
 */
public enum RecoveryCategory {
    KEYWORD_ALTERNATIVE,          // Canonical job title or keyword variation
    SKILL_RELAXATION,             // Relaxing strict AND skill conjunctions or suggesting canonical complementary skills
    LOCATION_EXPANSION,           // Expanding to parent state/country or remote option
    EXPERIENCE_BROADENING,        // Widening narrow or inverted experience brackets
    FILTER_RELAXATION,            // Relaxing optional filters (employment type, department, work mode)
    BOOLEAN_SIMPLIFICATION,       // Grouping dense AND constraints into OR clauses while preserving NOT
    NATURAL_LANGUAGE_REFINEMENT   // Clarifying ambiguous natural language query components
}


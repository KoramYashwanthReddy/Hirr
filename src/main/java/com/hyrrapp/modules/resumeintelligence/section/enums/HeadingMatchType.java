package com.hyrrapp.modules.resumeintelligence.section.enums;

/**
 * Deterministic evidence classification explaining how a heading was matched.
 */
public enum HeadingMatchType {
    /**
     * Exact dictionary match against normalized heading keywords.
     */
    EXACT_DICTIONARY("Exact Dictionary Match"),

    /**
     * Approved synonym match from heading canonical dictionary.
     */
    SYNONYM_DICTIONARY("Synonym Dictionary Match"),

    /**
     * Matched via colon-terminated heading pattern (e.g. 'WORK EXPERIENCE:').
     */
    COLON_TERMINATED("Colon-Terminated Heading"),

    /**
     * Matched via prefixed enumeration or markdown prefix (e.g. '1. Education', '## Experience').
     */
    PREFIXED_PATTERN("Prefixed Pattern Heading"),

    /**
     * Section boundary inferred from structural layout blocks (Module 05).
     */
    STRUCTURAL_LAYOUT("Structural Layout Block"),

    /**
     * Unclassified preamble or initial banner before any heading.
     */
    PREAMBLE("Implicit Document Preamble");

    private final String description;

    HeadingMatchType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}


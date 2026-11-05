package com.hyrrapp.search.crossprofile;

/**
 * Match type classification for skill and competency cross-profile resolution (Module 69).
 */
public enum CompetencyMatchType {

    /**
     * Exact verbatim match of skill string.
     */
    EXACT,

    /**
     * Normalized match after case/punctuation folding.
     */
    NORMALIZED,

    /**
     * Resolved to the identical canonical skill entity in the SkillTaxonomyRegistry.
     */
    CANONICAL,

    /**
     * Resolved through a declared synonym entry.
     */
    CONFIGURED_SYNONYM,

    /**
     * Mapped through an explicit competency-to-skill definition.
     */
    EXPLICIT_COMPETENCY_MAPPING,

    /**
     * Related skill belonging to the same functional taxonomy category.
     */
    RELATED_SKILL
}


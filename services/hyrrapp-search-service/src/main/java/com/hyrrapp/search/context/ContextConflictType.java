package com.hyrrapp.search.context;

/**
 * Types of semantic conflicts detected during context interpretation and query merging (Module 64).
 */
public enum ContextConflictType {
    NONE,
    INCOMPATIBLE_LOCATIONS,
    CONFLICTING_EXPERIENCE,
    CONTRADICTORY_SKILL,
    CONTRADICTORY_WORK_MODE,
    AMBIGUOUS_REFERENCE,
    UNAUTHORIZED_PRIVILEGED_FIELD
}


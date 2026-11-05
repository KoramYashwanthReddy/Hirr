package com.hyrrapp.search.skillmatching;

/**
 * Method through which a skill match was deterministically identified (Module 66).
 */
public enum SkillMatchMethod {
    EXACT,
    NORMALIZED,
    CANONICAL,
    CONFIGURED_SYNONYM,
    RELATED_SKILL,
    NONE
}

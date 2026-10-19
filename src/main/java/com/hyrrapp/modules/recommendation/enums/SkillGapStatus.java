package com.hyrrapp.modules.recommendation.enums;

/**
 * Classification of a candidate's skill state against job role requirements.
 */
public enum SkillGapStatus {
    /**
     * User possesses established, evidence-supported proficiency meeting requirement.
     */
    STRONG_MATCH,

    /**
     * User has declared or beginner proficiency that requires deepening.
     */
    PARTIAL_MATCH,

    /**
     * User possesses a closely related or complementary technical skill.
     */
    RELATED_MATCH,

    /**
     * Core mandatory requirement absent from user profile.
     */
    MISSING_SKILL,

    /**
     * Secondary or preferred requirement absent from user profile.
     */
    OPTIONAL_SKILL
}

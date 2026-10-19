package com.hyrrapp.modules.recommendation.enums;

/**
 * Verification state of a skill in a user's professional profile.
 */
public enum SkillVerificationStatus {
    /**
     * Declared directly by the user without third-party or assessment evidence.
     */
    DECLARED,

    /**
     * Supported by linked experience, education, or project records.
     */
    EVIDENCE_SUPPORTED,

    /**
     * Formally verified through skills assessment or platform endorsement.
     */
    VERIFIED
}

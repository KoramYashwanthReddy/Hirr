package com.hyrrapp.modules.resumeintelligence.duplicate.enums;

/**
 * High-level category of duplicate relationship identified by the system.
 */
public enum DuplicateCategory {
    /**
     * Exact binary or cryptographic checksum match (identical file contents).
     */
    EXACT_DOCUMENT,

    /**
     * Substantially identical extracted text / normalized resume content.
     */
    NORMALIZED_CONTENT,

    /**
     * Resume appears to be a newer revision / version of the same candidate's resume.
     */
    RELATED_RESUME_VERSION,

    /**
     * Authoritative contact or identity evidence indicates two candidate accounts belong to the same person.
     */
    POTENTIAL_CANDIDATE,

    /**
     * Active concurrent application duplicate for the same job posting.
     */
    ACTIVE_APPLICATION,

    /**
     * Insufficient or conflicting evidence prevents definitive categorization.
     */
    UNCERTAIN_MATCH
}


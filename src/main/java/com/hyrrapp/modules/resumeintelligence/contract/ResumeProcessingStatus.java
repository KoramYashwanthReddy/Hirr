package com.hyrrapp.modules.resumeintelligence.contract;

/**
 * Processing lifecycle statuses for candidate resume extraction jobs.
 */
public enum ResumeProcessingStatus {
    QUEUED,
    EXTRACTING_TEXT,
    SEGMENTING_SECTIONS,
    EXTRACTING_ENTITIES,
    CANONICALIZING_SKILLS,
    STAGING_COMPLETED,
    APPROVAL_PENDING,
    PROFILE_ENRICHED,
    FAILED,
    QUOTA_EXCEEDED
}


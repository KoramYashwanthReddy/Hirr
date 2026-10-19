package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.dto.DataRetentionCleanupSummary;
import com.hyrrapp.modules.company.dto.DataRetentionPolicyDto;

/**
 * Enterprise service governing data retention, periodic cleanup, and privacy lifecycle (Module 28).
 */
public interface VerificationDataRetentionService {

    /**
     * Executes an idempotent cleanup cycle of expired and obsolete verification artifacts.
     *
     * @param actorEmail The identity or system initiating the retention cleanup.
     * @return Summary of purged artifacts.
     */
    DataRetentionCleanupSummary executeRetentionCleanup(String actorEmail);

    /**
     * Retrieves the current active retention policy configuration.
     */
    DataRetentionPolicyDto getRetentionPolicy();

    /**
     * Updates retention policy configuration with administrative privileges.
     */
    DataRetentionPolicyDto updateRetentionPolicy(DataRetentionPolicyDto update, String actorEmail);
}

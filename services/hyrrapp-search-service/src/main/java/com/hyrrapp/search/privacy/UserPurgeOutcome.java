package com.hyrrapp.search.privacy;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Result report for a user data privacy purge (e.g. GDPR Right-to-be-Forgotten).
 */
@Value
@Builder
public class UserPurgeOutcome {
    Long userId;
    boolean searchHistoryPurged;
    boolean candidateProfileDeleted;
    boolean cacheEvicted;
    String auditReference;
    LocalDateTime purgedAt;
}


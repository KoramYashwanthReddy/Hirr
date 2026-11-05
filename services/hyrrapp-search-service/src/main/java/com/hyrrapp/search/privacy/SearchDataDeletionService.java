package com.hyrrapp.search.privacy;

import com.hyrrapp.search.document.SearchEntityType;

/**
 * Service boundary for authoritative search data deletion, privacy erasure,
 * and anti-resurrection tombstone enforcement (Module 44).
 */
public interface SearchDataDeletionService {

    /**
     * Executes authoritative deletion of an entity across OpenSearch, projection storage,
     * search caches, and persists an anti-resurrection tombstone.
     */
    DeletionOutcome deleteEntity(SearchEntityType entityType, Long entityId, Long tenantId, Long version, String reason);

    /**
     * Executes privacy-compliant user erasure (GDPR Right-to-be-Forgotten):
     * purges user search history, removes candidate profile index if applicable,
     * invalidates caches, and records an auditable event.
     */
    UserPurgeOutcome purgeUserData(Long userId, String reason);

    /**
     * Executes tenant lifecycle purge:
     * removes all tenant job postings, recruitment documents, company profile,
     * tenant popular searches, and tenant cache entries.
     */
    TenantPurgeOutcome purgeTenantData(Long tenantId, String reason);

    /**
     * Validates whether an entity has been deleted and cannot be resurrected
     * by incoming events with stale version numbers.
     */
    boolean isTombstoned(SearchEntityType entityType, Long entityId, Long incomingVersion);

    /**
     * Removes tombstones that have passed their retention period.
     */
    int pruneExpiredTombstones();
}


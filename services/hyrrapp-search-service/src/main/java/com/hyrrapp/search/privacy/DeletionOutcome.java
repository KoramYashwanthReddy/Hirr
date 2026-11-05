package com.hyrrapp.search.privacy;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Result report for an entity deletion from the search platform.
 */
@Value
@Builder
public class DeletionOutcome {
    String entityType;
    Long entityId;
    Long tenantId;
    boolean openSearchDeleted;
    boolean projectionDeleted;
    boolean tombstoneCreated;
    boolean cacheEvicted;
    LocalDateTime deletedAt;
}


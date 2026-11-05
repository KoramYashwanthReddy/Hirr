package com.hyrrapp.common.search.outbox;

/**
 * Validated lifecycle actions representing search-relevant operations on authoritative business entities.
 */
public enum SearchOutboxAction {
    CREATED,
    UPDATED,
    STATUS_CHANGED,
    VISIBILITY_CHANGED,
    DELETED
}


package com.hyrrapp.search.reconciliation;

/**
 * Classification of discrepancies discovered between PostgreSQL authoritative state
 * and OpenSearch derived index representations.
 */
public enum DiscrepancyType {
    /**
     * Authoritative source record is eligible for search, but its derived document is absent in OpenSearch.
     */
    MISSING_DOCUMENT,

    /**
     * Derived document exists in OpenSearch, but its version or contents are behind the authoritative source record.
     */
    STALE_DOCUMENT,

    /**
     * Document exists in OpenSearch, but no corresponding authoritative source record exists in PostgreSQL.
     */
    ORPHANED_DOCUMENT,

    /**
     * Document exists in OpenSearch, but its source record in PostgreSQL is in an ineligible state (ARCHIVED, DRAFT, DELETED).
     */
    INELIGIBLE_DOCUMENT,

    /**
     * Unresolvable state or conflicting versions requiring manual investigation.
     */
    CONFLICT_STATE
}


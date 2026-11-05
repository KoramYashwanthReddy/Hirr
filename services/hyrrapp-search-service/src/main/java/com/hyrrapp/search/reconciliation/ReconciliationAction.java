package com.hyrrapp.search.reconciliation;

/**
 * Corrective or diagnostic action determined for a reconciled entity.
 */
public enum ReconciliationAction {
    /**
     * Index the missing canonical document into the OpenSearch write alias.
     */
    INDEX_MISSING,

    /**
     * Update the stale OpenSearch document with fresh authoritative source state.
     */
    UPDATE_STALE,

    /**
     * Delete the confirmed orphaned document from OpenSearch.
     */
    DELETE_ORPHAN,

    /**
     * Delete the ineligible document from OpenSearch to preserve search visibility rules.
     */
    DELETE_INELIGIBLE,

    /**
     * No action required: document is verified up-to-date with authoritative source.
     */
    SKIP_UP_TO_DATE,

    /**
     * No action required: source record is ineligible and document is correctly absent.
     */
    SKIP_INELIGIBLE
}


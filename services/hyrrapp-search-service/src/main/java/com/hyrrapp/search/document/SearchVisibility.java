package com.hyrrapp.search.document;

/**
 * Standardized privacy and visibility classification for search documents.
 */
public enum SearchVisibility {

    /**
     * Publicly visible to all search queries, including anonymous guests and job seekers.
     */
    PUBLIC,

    /**
     * Visible only to authorized recruiters and administrators belonging to the owning company.
     */
    COMPANY_INTERNAL,

    /**
     * Private to the individual owner/creator and platform super administrators.
     */
    PRIVATE,

    /**
     * Tombstoned / marked for deletion; must be excluded from search queries.
     */
    DELETED
}


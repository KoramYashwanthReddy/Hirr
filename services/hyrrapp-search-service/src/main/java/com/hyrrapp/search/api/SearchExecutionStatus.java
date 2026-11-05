package com.hyrrapp.search.api;

/**
 * Execution status indicator for Unified Search API responses.
 */
public enum SearchExecutionStatus {
    /**
     * Search execution completed across all requested and supported entity domains.
     */
    SUCCESS,

    /**
     * At least one requested domain succeeded, while one or more other requested domains failed, timed out, or were unsupported.
     */
    PARTIAL_SUCCESS,

    /**
     * Search execution engine is currently unavailable or not yet implemented for requested domain.
     */
    ENGINE_UNAVAILABLE
}


package com.hyrrapp.search.orchestration;

/**
 * Execution outcome state for an individual search domain during Universal Search Orchestration (Module 23).
 */
public enum DomainExecutionState {
    /**
     * Domain query executed successfully and returned one or more matching documents.
     */
    SUCCESS,

    /**
     * Domain query executed successfully and returned zero matching documents.
     */
    SUCCESS_EMPTY,

    /**
     * Domain query failed due to an execution or infrastructure error.
     */
    FAILED,

    /**
     * Domain is registered in the canonical registry but has no active retrieval implementation or read alias.
     */
    SKIPPED_UNSUPPORTED,

    /**
     * Caller lacks required role permissions or trusted server-side tenant context for this domain.
     */
    SKIPPED_UNAUTHORIZED,

    /**
     * Domain query exceeded the configured execution timeout.
     */
    TIMED_OUT;

    public boolean isSuccessful() {
        return this == SUCCESS || this == SUCCESS_EMPTY;
    }
}


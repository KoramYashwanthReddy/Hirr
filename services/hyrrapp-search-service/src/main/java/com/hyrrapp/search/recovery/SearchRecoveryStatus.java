package com.hyrrapp.search.recovery;

/**
 * State machine stages for HUSP disaster recovery workflows (Module 52).
 */
public enum SearchRecoveryStatus {
    /**
     * Recovery plan has been drafted and registered.
     */
    PLANNED,

    /**
     * Preflight dependency checks (Postgres, OpenSearch, Redis, Tombstones) verified.
     */
    DEPENDENCIES_VERIFIED,

    /**
     * Rebuilding clean search index from authoritative PostgreSQL projections.
     */
    RECONSTRUCTING_INDEX,

    /**
     * Reconciling concurrent CDC outbox events and verifying tombstones.
     */
    RECONCILING_CDC,

    /**
     * Executing source-to-index consistency validation.
     */
    VERIFYING_CONSISTENCY,

    /**
     * Pre-cutover consistency gate passed.
     */
    GATE_PASSED,

    /**
     * Atomic alias cutover completed; live traffic switched to recovered index.
     */
    CUTOVER_COMPLETED,

    /**
     * Emergency rollback executed; traffic restored to previous index.
     */
    ROLLED_BACK,

    /**
     * Recovery failed; search platform preserved in safe state.
     */
    FAILED,

    /**
     * Recovery blocked by unmet preflight preconditions (e.g. database down).
     */
    BLOCKED;

    public boolean isTerminal() {
        return this == CUTOVER_COMPLETED || this == ROLLED_BACK || this == FAILED || this == BLOCKED;
    }

    public boolean isReadyForActivation() {
        return this == GATE_PASSED;
    }
}


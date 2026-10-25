package com.hyrrapp.common.cutover;

/**
 * Release and cutover gate verdicts as defined in Module 57 Phase 3.
 */
public enum CutoverGateVerdict {
    /**
     * All mandatory prerequisites are verified and human approval is recorded.
     */
    GO,

    /**
     * Only explicitly permitted, non-critical, documented conditions remain,
     * with an approved risk decision and strictly bounded rollout.
     */
    CONDITIONAL_GO,

    /**
     * One or more mandatory requirements (e.g. data ownership, rollback, security)
     * are missing or failing.
     */
    NO_GO,

    /**
     * Required evidence, dependencies, or safe non-5432 verification environments
     * are unavailable.
     */
    BLOCKED
}

package com.hyrrapp.modules.automation.enums;

/**
 * Validated lifecycle status for workflow rules (Module 33).
 * DRAFT -> VALIDATING -> READY_FOR_APPROVAL -> APPROVED -> PUBLISHED -> PAUSED -> RETIRED
 */
public enum WorkflowLifecycleStatus {
    DRAFT,
    VALIDATING,
    READY_FOR_APPROVAL,
    APPROVED,
    PUBLISHED,
    PAUSED,
    RETIRED;

    public boolean isExecutable() {
        return this == PUBLISHED;
    }

    public boolean isMutable() {
        return this == DRAFT;
    }
}


package com.hyrrapp.modules.integration.versioning.model;

/**
 * Review and approval workflow states for a configuration change.
 */
public enum ChangeApprovalStatus {
    NOT_REQUIRED,
    DRAFT,
    PENDING_REVIEW,
    APPROVED,
    REJECTED,
    CHANGES_REQUESTED,
    CANCELLED
}

package com.hyrrapp.modules.referral.model;

/**
 * Lifecycle review and resolution states for referral attribution conflicts.
 * Module 17: Multi-Click Attribution, Duplicate Claims & Attribution Conflict Resolution.
 */
public enum ConflictStatus {
    DETECTED,
    AUTO_RESOLVED,
    PENDING_REVIEW,
    RESOLVED,
    DISMISSED
}


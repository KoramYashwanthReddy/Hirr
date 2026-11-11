package com.hyrrapp.modules.referral.model;

/**
 * Permitted resolution decisions for attribution conflict management and arbitration.
 * Module 17: Multi-Click Attribution, Duplicate Claims & Attribution Conflict Resolution.
 */
public enum ConflictResolutionDecision {
    PRESERVE_EXISTING,
    REASSIGN_TO_COMPETING,
    DISMISS_INVALID,
    SPLIT_CREDIT_DECLINED,
    MANUAL_CORRECTION
}


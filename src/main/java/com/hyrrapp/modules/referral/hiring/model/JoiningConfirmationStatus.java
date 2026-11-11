package com.hyrrapp.modules.referral.hiring.model;

/**
 * Authoritative candidate joining confirmation states for Module 34.
 */
public enum JoiningConfirmationStatus {
    NOT_YET_DUE,
    AWAITING_CONFIRMATION,
    CONFIRMATION_SUBMITTED,
    PENDING_VERIFICATION,
    CONFIRMED,
    UNABLE_TO_VERIFY,
    REVOKED,
    SUPERSEDED
}


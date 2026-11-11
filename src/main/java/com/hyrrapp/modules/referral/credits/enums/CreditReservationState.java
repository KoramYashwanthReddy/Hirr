package com.hyrrapp.modules.referral.credits.enums;

/**
 * Reservation and redemption processing states (Module 56 Section 9).
 */
public enum CreditReservationState {
    RESERVED,
    CONSUMED,
    RELEASED,
    EXPIRED,
    FAILED_RECOVERY_REQUIRED
}


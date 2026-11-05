package com.hyrrapp.modules.messaging.reliability.enums;

/**
 * State of repair execution for reconciliation inconsistencies (Module 36).
 */
public enum RepairStatus {
    PENDING,
    REPAIRED,
    MANUAL_REQUIRED,
    UNREPAIRABLE
}


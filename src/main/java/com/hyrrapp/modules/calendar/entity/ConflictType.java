package com.hyrrapp.modules.calendar.entity;

public enum ConflictType {
    TIME_MODIFIED,
    EVENT_DELETED_EXTERNALLY,
    CONCURRENT_MODIFICATION,
    STATUS_MISMATCH,
    RECURRENCE_DIVERGENCE
}

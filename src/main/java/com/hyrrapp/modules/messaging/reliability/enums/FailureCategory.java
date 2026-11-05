package com.hyrrapp.modules.messaging.reliability.enums;

/**
 * Root cause failure categories for message processing (Module 36).
 */
public enum FailureCategory {
    TRANSIENT,
    PERMANENT_SCHEMA_VIOLATION,
    PERMANENT_PAYLOAD_CORRUPT,
    BUSINESS_RULE_VIOLATION,
    DEPENDENCY_OUTAGE,
    SECURITY_VIOLATION,
    UNRESOLVED
}


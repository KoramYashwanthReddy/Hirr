package com.hyrrapp.modules.email.entity;

public enum EmailStatus {
    QUEUED,
    SENDING,
    PROCESSING,
    ACCEPTED,
    DELIVERED,
    SENT,
    FAILED,
    RETRY_SCHEDULED,
    SUPPRESSED
}

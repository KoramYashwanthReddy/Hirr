package com.hyrrapp.modules.jobs.enums;

public enum JobStatus {
    SCHEDULED,
    PENDING,
    CLAIMED,
    RUNNING,
    RETRY_WAIT,
    SUCCEEDED,
    FAILED,
    DEAD_LETTER,
    CANCELLED
}

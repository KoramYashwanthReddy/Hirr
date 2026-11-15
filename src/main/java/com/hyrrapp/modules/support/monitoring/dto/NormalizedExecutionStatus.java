package com.hyrrapp.modules.support.monitoring.dto;

public enum NormalizedExecutionStatus {
    PENDING,
    RUNNING,
    SUCCEEDED,
    RETRYING,
    FAILED,
    CANCELLED,
    DEAD_LETTERED,
    UNKNOWN
}


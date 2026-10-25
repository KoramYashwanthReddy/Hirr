package com.hyrrapp.common.observability.tracing;

/**
 * Standard span execution status.
 */
public enum SpanStatus {
    /** The default status; operation completed without explicit success or error status */
    UNSET,

    /** The operation completed successfully */
    OK,

    /** The operation completed with an error */
    ERROR
}

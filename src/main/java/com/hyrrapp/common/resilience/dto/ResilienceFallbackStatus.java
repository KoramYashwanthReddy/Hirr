package com.hyrrapp.common.resilience.dto;

public enum ResilienceFallbackStatus {
    NONE,
    STALE_CACHE,
    DEGRADED_EMPTY,
    QUEUED_DURABLE,
    FAST_FAIL_ERROR
}


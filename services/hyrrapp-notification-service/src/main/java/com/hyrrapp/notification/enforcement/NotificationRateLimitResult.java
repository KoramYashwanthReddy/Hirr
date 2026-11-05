package com.hyrrapp.notification.enforcement;

import lombok.Builder;
import lombok.Getter;

/**
 * Module 28: Result of a Rate-Limiting Evaluation.
 */
@Getter
@Builder
public class NotificationRateLimitResult {

    private final boolean allowed;
    private final String tier;
    private final int limit;
    private final long remaining;
    private final long resetSeconds;
    private final boolean degraded;
    private final String key;

    public static NotificationRateLimitResult allowed(
            String tier, int limit, long remaining, long resetSeconds, boolean degraded, String key) {
        return NotificationRateLimitResult.builder()
                .allowed(true)
                .tier(tier)
                .limit(limit)
                .remaining(remaining)
                .resetSeconds(resetSeconds)
                .degraded(degraded)
                .key(key)
                .build();
    }

    public static NotificationRateLimitResult rejected(
            String tier, int limit, long resetSeconds, boolean degraded, String key) {
        return NotificationRateLimitResult.builder()
                .allowed(false)
                .tier(tier)
                .limit(limit)
                .remaining(0)
                .resetSeconds(resetSeconds)
                .degraded(degraded)
                .key(key)
                .build();
    }
}


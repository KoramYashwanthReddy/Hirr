package com.hyrrapp.gateway.ratelimit;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

/**
 * Outcome of an edge rate limit evaluation (Module 12).
 */
@Getter
@Builder
@ToString
public class RateLimitResult {

    private final boolean allowed;
    private final String tier;
    private final int limit;
    private final long remaining;
    private final long resetSeconds;
    private final boolean degraded;
    private final String key;

    public static RateLimitResult allowed(String tier, int limit, long remaining, long resetSeconds, boolean degraded, String key) {
        return RateLimitResult.builder()
                .allowed(true)
                .tier(tier)
                .limit(limit)
                .remaining(Math.max(0, remaining))
                .resetSeconds(Math.max(1, resetSeconds))
                .degraded(degraded)
                .key(key)
                .build();
    }

    public static RateLimitResult rejected(String tier, int limit, long resetSeconds, boolean degraded, String key) {
        return RateLimitResult.builder()
                .allowed(false)
                .tier(tier)
                .limit(limit)
                .remaining(0)
                .resetSeconds(Math.max(1, resetSeconds))
                .degraded(degraded)
                .key(key)
                .build();
    }
}

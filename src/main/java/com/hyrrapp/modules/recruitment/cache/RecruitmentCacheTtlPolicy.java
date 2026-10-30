package com.hyrrapp.modules.recruitment.cache;

import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Explicit TTL and cache stampede prevention policies for recruitment data (Module 36).
 * Incorporates bounded jitter (+/- 10%) to prevent simultaneous synchronized cache expiration.
 */
@Component
public class RecruitmentCacheTtlPolicy {

    public static final long SUMMARY_TTL_SECONDS = 120L;
    public static final long FUNNEL_TTL_SECONDS = 180L;
    public static final long OPERATIONS_TTL_SECONDS = 60L;
    public static final long DURATIONS_TTL_SECONDS = 300L;
    public static final long JOB_OVERVIEW_TTL_SECONDS = 300L;

    /**
     * Applies bounded jitter (+/- 10%) to the base TTL to mitigate stampedes.
     * Guaranteed to never return less than 10 seconds.
     */
    public long computeJitteredTtl(long baseTtlSeconds) {
        if (baseTtlSeconds <= 10) return Math.max(baseTtlSeconds, 5L);

        double jitterFactor = 0.90 + (ThreadLocalRandom.current().nextDouble() * 0.20); // 0.90 to 1.10
        long jittered = Math.round(baseTtlSeconds * jitterFactor);
        return Math.max(jittered, 10L);
    }
}


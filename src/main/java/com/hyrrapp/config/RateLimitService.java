package com.hyrrapp.config;

public interface RateLimitService {

    record RateLimitResult(boolean allowed, int limit, long remaining, long resetSeconds) {}

    boolean tryConsume(String rateType, String clientIp, int maxAllowedPerMinute);

    default RateLimitResult checkLimit(String rateType, String clientIp, int maxAllowedPerMinute) {
        boolean allowed = tryConsume(rateType, clientIp, maxAllowedPerMinute);
        return new RateLimitResult(allowed, maxAllowedPerMinute, allowed ? Math.max(0, maxAllowedPerMinute - 1) : 0, 60);
    }

    default boolean isDegraded() {
        return false;
    }
}


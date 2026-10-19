package com.hyrrapp.config;

public interface RateLimitService {

    boolean tryConsume(String rateType, String clientIp, int maxAllowedPerMinute);

    default boolean isDegraded() {
        return false;
    }
}

package com.hyrrapp.gateway.ratelimit;

/**
 * Interface defining atomic rate-limit evaluation operations.
 */
public interface RedisRateLimitOperations {

    /**
     * Atomically increments the counter for the given key and evaluates whether the request is allowed.
     *
     * @param key           Redis key
     * @param tier          Tier name (e.g. auth, search, standard)
     * @param limit         Max requests per window
     * @param windowSeconds Window length in seconds
     * @param failClosed    Whether this tier fails closed if Redis is unavailable
     * @return RateLimitResult indicating allowed/rejected status and remaining capacity
     */
    RateLimitResult tryConsume(String key, String tier, int limit, int windowSeconds, boolean failClosed);

    /**
     * Checks if Redis is currently connected and operational.
     */
    boolean isRedisAvailable();
}

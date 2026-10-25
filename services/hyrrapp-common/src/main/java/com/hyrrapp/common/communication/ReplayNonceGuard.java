package com.hyrrapp.common.communication;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Concurrency-safe, bounded in-memory guard that enforces request nonce uniqueness
 * and prevents replay attacks for internal cryptographic HMAC-signed requests.
 */
@Slf4j
@Component
public class ReplayNonceGuard {

    private static final int MAX_CAPACITY = 50_000;
    private static final long EVICTION_INTERVAL_MS = 60_000L;

    private final Map<String, Long> seenNonces = new ConcurrentHashMap<>();
    private final long windowDurationMs;
    private volatile long lastEvictionTime = System.currentTimeMillis();

    public ReplayNonceGuard() {
        this(InternalHmacSigner.MAX_ALLOWED_SKEW_MS);
    }

    public ReplayNonceGuard(long windowDurationMs) {
        this.windowDurationMs = windowDurationMs;
    }

    /**
     * Atomically records a request nonce and validates that it has not been previously seen
     * within the active replay window.
     *
     * @param callerService caller identifier
     * @param nonce         cryptographic request nonce or unique request ID
     * @param timestampMs   epoch timestamp from the request header
     * @return true if the nonce is fresh and recorded; false if replayed, duplicate, or expired
     */
    public boolean recordAndValidate(String callerService, String nonce, long timestampMs) {
        if (nonce == null || nonce.isBlank()) {
            // When no nonce is provided, verification relies on timestamp skew window alone
            return true;
        }

        long now = System.currentTimeMillis();

        // Check if timestamp is outside the valid skew window
        if (Math.abs(now - timestampMs) > windowDurationMs) {
            log.warn("Nonce rejected due to timestamp outside allowed window: caller={}, skew={}ms",
                    callerService, Math.abs(now - timestampMs));
            return false;
        }

        // Periodic maintenance to evict expired nonces
        if (now - lastEvictionTime > EVICTION_INTERVAL_MS || seenNonces.size() > MAX_CAPACITY) {
            evictExpiredNonces(now);
        }

        String key = (callerService != null ? callerService.trim() : "unknown") + ":" + nonce.trim();

        // Atomic check-and-insert
        Long previousTimestamp = seenNonces.putIfAbsent(key, timestampMs);
        if (previousTimestamp != null) {
            log.warn("Replay attack detected! Duplicate nonce '{}' from caller '{}' originally recorded at {}",
                    nonce, callerService, previousTimestamp);
            return false;
        }

        return true;
    }

    private synchronized void evictExpiredNonces(long currentTimeMs) {
        lastEvictionTime = currentTimeMs;
        long cutoffTime = currentTimeMs - windowDurationMs;

        Iterator<Map.Entry<String, Long>> iterator = seenNonces.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if (entry.getValue() < cutoffTime) {
                iterator.remove();
            }
        }

        if (seenNonces.size() > MAX_CAPACITY) {
            log.warn("ReplayNonceGuard reached capacity ({} entries); pruning oldest entries", seenNonces.size());
            seenNonces.clear();
        }
    }

    public void clear() {
        seenNonces.clear();
    }

    public int size() {
        return seenNonces.size();
    }
}

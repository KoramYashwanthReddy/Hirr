package com.hyrrapp.search.cache;

import lombok.Getter;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe operational metrics for HUSP search caching (Module 43).
 *
 * <p>Tracks hit/miss ratios, tier distributions (L1 vs L2), and failure fallbacks
 * without recording raw queries, tenant IDs, or user PII.</p>
 */
@Getter
public class SearchCacheMetrics {

    private final AtomicLong hits = new AtomicLong(0);
    private final AtomicLong misses = new AtomicLong(0);
    private final AtomicLong puts = new AtomicLong(0);
    private final AtomicLong evictions = new AtomicLong(0);
    private final AtomicLong l1Hits = new AtomicLong(0);
    private final AtomicLong l2Hits = new AtomicLong(0);
    private final AtomicLong l2Fallbacks = new AtomicLong(0);
    private final AtomicLong serializationErrors = new AtomicLong(0);

    public void recordHit(boolean isL1) {
        hits.incrementAndGet();
        if (isL1) {
            l1Hits.incrementAndGet();
        } else {
            l2Hits.incrementAndGet();
        }
    }

    public void recordMiss() {
        misses.incrementAndGet();
    }

    public void recordPut() {
        puts.incrementAndGet();
    }

    public void recordEviction(long count) {
        evictions.addAndGet(count);
    }

    public void recordL2Fallback() {
        l2Fallbacks.incrementAndGet();
    }

    public void recordSerializationError() {
        serializationErrors.incrementAndGet();
    }

    public double getHitRatio() {
        long h = hits.get();
        long total = h + misses.get();
        return total > 0 ? (double) h / total : 0.0d;
    }

    public long getFallbacks() {
        return l2Fallbacks.get();
    }

    public double getHitRate() {
        return getHitRatio();
    }

    public void reset() {
        hits.set(0);
        misses.set(0);
        puts.set(0);
        evictions.set(0);
        l1Hits.set(0);
        l2Hits.set(0);
        l2Fallbacks.set(0);
        serializationErrors.set(0);
    }
}

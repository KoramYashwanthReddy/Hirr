package com.hyrrapp.search.capacity;

import com.hyrrapp.search.reliability.BulkheadCapacityExceededException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Concurrency governor protecting the HUSP search execution pipeline from runaway thread allocation
 * and CPU saturation during high-volume traffic bursts.
 */
@Slf4j
@Component
public class SearchCapacityGovernor {

    public static final int DEFAULT_MAX_CONCURRENT_SEARCHES = 50;

    private final int maxConcurrentSearches;
    private final AtomicInteger activeSearches = new AtomicInteger(0);
    private final AtomicInteger rejectedSearches = new AtomicInteger(0);

    public SearchCapacityGovernor() {
        this(DEFAULT_MAX_CONCURRENT_SEARCHES);
    }

    public SearchCapacityGovernor(int maxConcurrentSearches) {
        this.maxConcurrentSearches = Math.max(1, maxConcurrentSearches);
    }

    /**
     * Executes a search task with concurrency admission control.
     *
     * @param operationName logical name for telemetry
     * @param task supplier generating search result
     * @param <T> result type
     * @return task output
     * @throws BulkheadCapacityExceededException if active concurrency exceeds capacity
     */
    public <T> T executeWithAdmissionControl(String operationName, Supplier<T> task) {
        int current = activeSearches.incrementAndGet();
        try {
            if (current > maxConcurrentSearches) {
                rejectedSearches.incrementAndGet();
                log.warn("Search concurrency limit saturated for '{}' (active: {}/{})",
                        operationName, current, maxConcurrentSearches);
                throw new BulkheadCapacityExceededException("search-capacity-governor");
            }
            return task.get();
        } finally {
            activeSearches.decrementAndGet();
        }
    }

    public int getActiveSearches() {
        return activeSearches.get();
    }

    public int getMaxConcurrentSearches() {
        return maxConcurrentSearches;
    }

    public int getRejectedSearchesCount() {
        return rejectedSearches.get();
    }

    public double getSaturationRatio() {
        return (double) activeSearches.get() / (double) maxConcurrentSearches;
    }
}


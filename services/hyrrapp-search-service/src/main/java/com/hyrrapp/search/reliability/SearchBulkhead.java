package com.hyrrapp.search.reliability;

import com.hyrrapp.search.observability.SearchOperationMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Concurrency bulkhead isolator for HUSP search execution paths (Module 48).
 * Limits maximum simultaneous calls to external search engines or heavy components,
 * protecting JVM memory and network socket pools from saturation.
 */
@Slf4j
public class SearchBulkhead {

    private final String name;
    private final SearchResilienceProperties.BulkheadProperties properties;
    private final Semaphore semaphore;
    private final ObjectProvider<SearchOperationMetrics> metricsProvider;

    public SearchBulkhead(
            String name,
            SearchResilienceProperties.BulkheadProperties properties,
            ObjectProvider<SearchOperationMetrics> metricsProvider) {
        this.name = name != null ? name : "search-bulkhead";
        this.properties = properties != null ? properties : new SearchResilienceProperties.BulkheadProperties();
        int permits = Math.max(1, this.properties.getMaxConcurrentCalls());
        this.semaphore = new Semaphore(permits);
        this.metricsProvider = metricsProvider;
    }

    public SearchBulkhead(String name, SearchResilienceProperties.BulkheadProperties properties) {
        this(name, properties, null);
    }

    public String getName() {
        return name;
    }

    /**
     * Attempts to acquire execution permit within configured acquire timeout.
     *
     * @return true if permit acquired, false if rejected due to saturation
     */
    public boolean tryAcquire() {
        if (!properties.isEnabled()) {
            return true;
        }

        try {
            boolean acquired = semaphore.tryAcquire(properties.getAcquireTimeoutMs(), TimeUnit.MILLISECONDS);
            if (!acquired) {
                log.warn("Bulkhead[{}] capacity saturated (available permits: {}/{})",
                        name, semaphore.availablePermits(), properties.getMaxConcurrentCalls());
                recordRejectionMetric();
            }
            return acquired;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Bulkhead[{}] permit acquisition interrupted", name);
            return false;
        }
    }

    /**
     * Releases an acquired permit back to the bulkhead pool.
     */
    public void release() {
        if (!properties.isEnabled()) {
            return;
        }
        semaphore.release();
    }

    public int getAvailablePermits() {
        return semaphore.availablePermits();
    }

    private void recordRejectionMetric() {
        if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
            try {
                metricsProvider.getIfAvailable().recordBulkheadRejection(name);
            } catch (Exception ex) {
                log.debug("Metric recording suppressed error: {}", ex.getMessage());
            }
        }
    }
}


package com.hyrrapp.search.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Central Micrometer metrics collector for HUSP search operations (Module 45).
 * <p>
 * Enforces strictly bounded, low-cardinality tag dimensions to prevent metric series explosion.
 * Prohibits raw search queries, emails, user IDs, candidate IDs, tenant IDs, tokens, or document content.
 */
@Slf4j
@Component
public class SearchOperationMetrics {

    private static final Set<String> ALLOWED_DOMAINS = Set.of(
            "job", "jobs", "company", "companies", "candidate", "candidates",
            "document", "documents", "content", "recruitment_content", "facet", "facets",
            "suggestion", "suggestions", "autocomplete", "typeahead", "recent", "popular",
            "query_suggestions", "unified", "admin", "history", "all"
    );

    private static final Set<String> ALLOWED_STATUSES = Set.of(
            "success", "empty", "validation_error", "auth_error", "error"
    );

    private static final Set<String> ALLOWED_AUTH_TIERS = Set.of(
            "public", "candidate", "user", "recruiter", "admin", "internal", "unknown"
    );

    private static final Set<String> ALLOWED_ENGINES = Set.of(
            "opensearch", "local_projection"
    );

    private static final Set<String> ALLOWED_CACHE_TIERS = Set.of(
            "l1", "l2", "both"
    );

    private static final Set<String> ALLOWED_CACHE_OPERATIONS = Set.of(
            "get", "put", "evict", "fallback"
    );

    private static final Set<String> ALLOWED_CACHE_OUTCOMES = Set.of(
            "hit", "miss", "fallback", "error", "evicted", "success"
    );

    private static final Set<String> ALLOWED_DELETION_OPERATIONS = Set.of(
            "delete_entity", "purge_user", "purge_tenant", "prune_tombstones"
    );

    private static final Set<String> ALLOWED_ERROR_CATEGORIES = Set.of(
            "invalid_request", "authorization_denied", "dependency_unavailable",
            "timeout", "indexing_error", "event_processing_error", "cache_error",
            "cluster_error", "connection_refused", "unmapped", "internal_error",
            "circuit_open", "retry_exhausted", "bulkhead_rejected", "quarantined_poison", "rate_limited"
    );

    private final MeterRegistry meterRegistry;

    // Local atomic telemetry state for hermetic testing or environments without active MeterRegistry
    private final ConcurrentMap<String, AtomicLong> localCounters = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, AtomicLong> localDurationsNanos = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public SearchOperationMetrics(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.meterRegistry = meterRegistryProvider != null ? meterRegistryProvider.getIfAvailable() : null;
    }

    public SearchOperationMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void resetLocalCounters() {
        reset();
    }

    /**
     * Records a search request execution.
     *
     * @param domain canonical search domain
     * @param status outcome classification
     * @param authTier authorization tier
     * @param durationNanos elapsed execution time in nanoseconds
     * @param resultCount number of matching items returned
     */
    public void recordSearchRequest(String domain, String status, String authTier, long durationNanos, int resultCount) {
        String safeDomain = sanitize(domain, ALLOWED_DOMAINS, "all");
        String safeStatus = sanitize(status, ALLOWED_STATUSES, "error");
        String safeTier = sanitize(authTier, ALLOWED_AUTH_TIERS, "public");

        // 1. Increment request counter
        increment("husp.search.requests", "domain", safeDomain, "status", safeStatus, "auth_tier", safeTier);
        recordLocal("requests." + safeDomain + "." + safeStatus);

        // 2. Record duration timer
        recordTimer("husp.search.duration", durationNanos, "domain", safeDomain, "status", safeStatus);
        recordLocalDuration("duration." + safeDomain, durationNanos);

        // 3. Record result count distribution for successful searches
        if ("success".equals(safeStatus) || "empty".equals(safeStatus)) {
            recordSummary("husp.search.results.count", resultCount, "domain", safeDomain);
        }
    }

    public void recordSearchRequest(String domain, String status, String authTier, long durationNanos) {
        recordSearchRequest(domain, status, authTier, durationNanos, 0);
    }

    /**
     * Records search retrieval duration at the engine boundary.
     *
     * @param engine retrieval engine
     * @param domain search domain
     * @param durationNanos elapsed execution time in nanoseconds
     * @param success whether retrieval succeeded
     */
    public void recordRetrieval(String engine, String domain, long durationNanos, boolean success) {
        String safeEngine = sanitize(engine, ALLOWED_ENGINES, "local_projection");
        String safeDomain = sanitize(domain, ALLOWED_DOMAINS, "all");
        String status = success ? "success" : "failed";

        increment("husp.search.retrieval.requests", "engine", safeEngine, "domain", safeDomain, "status", status);
        recordTimer("husp.search.retrieval.duration", durationNanos, "engine", safeEngine, "domain", safeDomain, "status", status);
        recordLocal("retrieval." + safeEngine + "." + status);
    }

    public void recordRetrieval(String domain, String engine, boolean empty, long durationNanos) {
        recordRetrieval(engine, domain, durationNanos, !empty);
    }

    /**
     * Records cache operations (hit, miss, fallback, error).
     *
     * @param tier cache tier (l1, l2, both)
     * @param operation operation name (get, put, evict)
     * @param outcome outcome result (hit, miss, fallback, error, success)
     * @param durationNanos elapsed execution time in nanoseconds
     */
    public void recordCacheOperation(String tier, String operation, String outcome, long durationNanos) {
        String safeTier = sanitize(tier, ALLOWED_CACHE_TIERS, "l1");
        String safeOp = sanitize(operation, ALLOWED_CACHE_OPERATIONS, "get");
        String safeOutcome = sanitize(outcome, ALLOWED_CACHE_OUTCOMES, "hit");

        increment("husp.search.cache.operations", "tier", safeTier, "op", safeOp, "outcome", safeOutcome);
        if (durationNanos > 0) {
            recordTimer("husp.search.cache.duration", durationNanos, "tier", safeTier, "op", safeOp);
        }
        recordLocal("cache." + safeTier + "." + safeOutcome);
    }

    public void recordCacheOperation(String tier, String operation, String outcome) {
        recordCacheOperation(tier, operation, outcome, 0L);
    }

    public void recordOpenSearchError(String category) {
        recordError(category, "all");
    }

    /**
     * Records data deletion and privacy erasure operations.
     *
     * @param operation deletion operation type
     * @param durationNanos elapsed execution time in nanoseconds
     * @param success whether deletion completed successfully
     */
    public void recordDeletion(String operation, long durationNanos, boolean success) {
        String safeOp = sanitize(operation, ALLOWED_DELETION_OPERATIONS, "delete_entity");
        String status = success ? "success" : "failed";

        increment("husp.search.deletion.operations", "op", safeOp, "status", status);
        if (durationNanos > 0) {
            recordTimer("husp.search.deletion.duration", durationNanos, "op", safeOp, "status", status);
        }
        recordLocal("deletion." + safeOp + "." + status);
    }

    public void recordDeletion(String operation, String outcome, long durationNanos) {
        boolean success = "success".equalsIgnoreCase(outcome);
        recordDeletion(operation, durationNanos, success);
    }

    /**
     * Records categorized error events.
     *
     * @param category standardized error category
     * @param domain search domain where error originated
     */
    public void recordError(String category, String domain) {
        String safeCat = sanitize(category, ALLOWED_ERROR_CATEGORIES, "internal_error");
        String safeDomain = sanitize(domain, ALLOWED_DOMAINS, "all");

        increment("husp.search.errors", "category", safeCat, "domain", safeDomain);
        recordLocal("errors." + safeCat);
    }

    /**
     * Records retry attempts for resilient operations (Module 48).
     *
     * @param operation logical operation name
     * @param attempt attempt number (1-based)
     * @param success whether this retry attempt succeeded
     */
    public void recordRetry(String operation, int attempt, boolean success) {
        String safeOp = sanitize(operation, ALLOWED_DOMAINS, "all");
        String outcome = success ? "success" : "retry";
        increment("husp.search.retries", "op", safeOp, "outcome", outcome);
        recordLocal("retries." + safeOp + "." + outcome);
    }

    /**
     * Records circuit breaker state transitions (Module 48).
     *
     * @param name circuit breaker name
     * @param fromState previous state
     * @param toState target state
     */
    public void recordCircuitBreakerTransition(String name, String fromState, String toState) {
        increment("husp.search.circuit_breaker.transitions", "name", name, "from", fromState, "to", toState);
        recordLocal("circuit_breaker." + name + "." + toState);
    }

    /**
     * Records bulkhead capacity rejections (Module 48).
     *
     * @param name bulkhead name
     */
    public void recordBulkheadRejection(String name) {
        increment("husp.search.bulkhead.rejections", "name", name);
        recordLocal("bulkhead." + name + ".rejected");
        recordError("bulkhead_rejected", "all");
    }

    // Helper methods for Micrometer and local telemetry
    private void increment(String metricName, String... tags) {
        if (meterRegistry != null) {
            try {
                Counter.builder(metricName)
                        .tags(tags)
                        .register(meterRegistry)
                        .increment();
            } catch (Exception ex) {
                log.debug("Micrometer counter increment suppressed error: {}", ex.getMessage());
            }
        }
    }

    private void recordTimer(String metricName, long durationNanos, String... tags) {
        if (meterRegistry != null && durationNanos >= 0) {
            try {
                Timer.builder(metricName)
                        .tags(tags)
                        .register(meterRegistry)
                        .record(durationNanos, TimeUnit.NANOSECONDS);
            } catch (Exception ex) {
                log.debug("Micrometer timer recording suppressed error: {}", ex.getMessage());
            }
        }
    }

    private void recordSummary(String metricName, double amount, String... tags) {
        if (meterRegistry != null && amount >= 0) {
            try {
                DistributionSummary.builder(metricName)
                        .tags(tags)
                        .register(meterRegistry)
                        .record(amount);
            } catch (Exception ex) {
                log.debug("Micrometer summary recording suppressed error: {}", ex.getMessage());
            }
        }
    }

    private String sanitize(String value, Set<String> allowedValues, String defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        String normalized = value.trim().toLowerCase();
        return allowedValues.contains(normalized) ? normalized : defaultValue;
    }

    private void recordLocal(String key) {
        localCounters.computeIfAbsent(key, k -> new AtomicLong(0)).incrementAndGet();
    }

    private void recordLocalDuration(String key, long durationNanos) {
        localDurationsNanos.computeIfAbsent(key, k -> new AtomicLong(0)).addAndGet(durationNanos);
    }

    public long getLocalCount(String key) {
        AtomicLong val = localCounters.get(key);
        return val != null ? val.get() : 0L;
    }

    public Map<String, Long> getLocalCountersSnapshot() {
        Map<String, Long> snapshot = new ConcurrentHashMap<>();
        localCounters.forEach((k, v) -> snapshot.put(k, v.get()));
        return snapshot;
    }

    public void reset() {
        localCounters.clear();
        localDurationsNanos.clear();
    }
}

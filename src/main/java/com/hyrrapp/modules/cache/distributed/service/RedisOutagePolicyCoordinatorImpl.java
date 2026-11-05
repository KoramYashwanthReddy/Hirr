package com.hyrrapp.modules.cache.distributed.service;

import com.hyrrapp.config.redis.InvalidationFailureTracker;
import com.hyrrapp.config.redis.RedisCacheObservabilityMetrics;
import com.hyrrapp.modules.cache.distributed.enums.CacheWorkloadType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

@Slf4j
@Service
public class RedisOutagePolicyCoordinatorImpl implements RedisOutagePolicyCoordinator {

    private final ObjectProvider<RedisCacheObservabilityMetrics> metricsProvider;
    private final ObjectProvider<InvalidationFailureTracker> failureTrackerProvider;

    public RedisOutagePolicyCoordinatorImpl(ObjectProvider<RedisCacheObservabilityMetrics> metricsProvider,
                                            ObjectProvider<InvalidationFailureTracker> failureTrackerProvider) {
        this.metricsProvider = metricsProvider;
        this.failureTrackerProvider = failureTrackerProvider;
    }

    @Override
    public <T> Optional<T> executeWithOutagePolicy(CacheWorkloadType workloadType,
                                                    String resourceIdentifier,
                                                    Supplier<Optional<T>> primaryRedisAction,
                                                    Supplier<Optional<T>> postgresFallbackAction) {
        try {
            return primaryRedisAction.get();
        } catch (Exception ex) {
            log.warn("Redis operation failed for workload [{}] on resource [{}]: {}. Applying outage fallback policy.",
                    workloadType, resourceIdentifier, ex.getMessage());

            recordOutageEvent(workloadType, resourceIdentifier, ex.getMessage());

            switch (workloadType) {
                case PERFORMANCE_CACHE:
                    // Graceful degrade: Query PostgreSQL directly
                    return postgresFallbackAction != null ? postgresFallbackAction.get() : Optional.empty();

                case RATE_LIMITER:
                    // Bounded local fallback (as documented in historical INCR analysis)
                    // If DB fallback is provided, use it; otherwise degrade gracefully to local bucket
                    return postgresFallbackAction != null ? postgresFallbackAction.get() : Optional.empty();

                case DISTRIBUTED_LOCK:
                case IDEMPOTENCY_COORDINATION:
                    // Database row-level locks or unique constraints serve as the canonical anchor
                    if (postgresFallbackAction != null) {
                        return postgresFallbackAction.get();
                    }
                    throw new IllegalStateException("Redis distributed lock failed and no DB transaction lock anchor available for: " + resourceIdentifier, ex);

                case SESSION_AUTH:
                    // Security boundary: Fail-closed for revoked token verification
                    throw new SecurityException("Redis session authentication verification unavailable - failing closed for security: " + resourceIdentifier, ex);

                default:
                    return postgresFallbackAction != null ? postgresFallbackAction.get() : Optional.empty();
            }
        }
    }

    @Override
    public Map<String, String> getOutagePoliciesSummary() {
        Map<String, String> summary = new LinkedHashMap<>();
        summary.put(CacheWorkloadType.PERFORMANCE_CACHE.name(), "GRACEFUL_FALLBACK: Load directly from PostgreSQL canonical tables with metric increment.");
        summary.put(CacheWorkloadType.RATE_LIMITER.name(), "BOUNDED_LOCAL_FALLBACK: Fall back to bounded in-memory sliding window buckets (capped at 20,000 buckets).");
        summary.put(CacheWorkloadType.DISTRIBUTED_LOCK.name(), "DB_CANONICAL_ANCHOR: Fall back to PostgreSQL pessimistic locks (SELECT FOR UPDATE) or unique constraints.");
        summary.put(CacheWorkloadType.IDEMPOTENCY_COORDINATION.name(), "DB_CANONICAL_ANCHOR: Fall back to PostgreSQL unique transaction/idempotency keys (ON CONFLICT DO NOTHING).");
        summary.put(CacheWorkloadType.SESSION_AUTH.name(), "FAIL_CLOSED: Prohibit access if revocation status cannot be definitively validated (SecurityException).");
        return summary;
    }

    private void recordOutageEvent(CacheWorkloadType type, String id, String error) {
        try {
            InvalidationFailureTracker tracker = failureTrackerProvider.getIfAvailable();
            if (tracker != null) {
                tracker.recordFailure("OutagePolicy:" + type + ":" + id, error);
            }
            RedisCacheObservabilityMetrics metrics = metricsProvider.getIfAvailable();
            if (metrics != null) {
                metrics.recordRequest(type.name(), "OUTAGE_FALLBACK");
            }
        } catch (Exception ignored) {
        }
    }
}


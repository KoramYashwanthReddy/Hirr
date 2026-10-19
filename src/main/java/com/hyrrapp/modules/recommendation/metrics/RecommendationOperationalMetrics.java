package com.hyrrapp.modules.recommendation.metrics;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.resilience.RecommendationCircuitBreaker;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Enterprise Operational Metrics for the Recommendation Engine (Module 38).
 * Tracks request throughput, latency distribution timers, cache hit/miss rates,
 * circuit breaker states, and background task queue metrics using Micrometer.
 */
@Component
@Slf4j
public class RecommendationOperationalMetrics {

    private final MeterRegistry registry;

    private final Map<String, Counter> requestCounters = new ConcurrentHashMap<>();
    private final Map<String, Counter> cacheHitCounters = new ConcurrentHashMap<>();
    private final Map<String, Counter> cacheMissCounters = new ConcurrentHashMap<>();
    private final Map<String, Counter> emptyResultCounters = new ConcurrentHashMap<>();
    private final Map<String, Counter> errorCounters = new ConcurrentHashMap<>();
    private final Map<String, Timer> computationTimers = new ConcurrentHashMap<>();
    private final Map<String, Timer> taskTimers = new ConcurrentHashMap<>();

    private final Counter cacheErrorsCounter;
    private final Counter fallbackCounter;
    private final Counter tasksQueuedCounter;
    private final Counter tasksCompletedCounter;
    private final Counter tasksFailedCounter;
    private final Counter redisCommandFailuresCounter;
    private final Counter dbSlowQueriesCounter;

    private final AtomicInteger pendingTasksGauge = new AtomicInteger(0);
    private final AtomicInteger circuitBreakerStatusGauge = new AtomicInteger(0); // 0 = CLOSED/HEALTHY, 1 = HALF_OPEN, 2 = OPEN/DEGRADED

    public RecommendationOperationalMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.registry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();

        this.cacheErrorsCounter = Counter.builder("recommendation.cache.errors.total")
                .description("Total recommendation cache exceptions / Redis failures")
                .register(this.registry);

        this.fallbackCounter = Counter.builder("recommendation.fallback.invocations.total")
                .description("Total degraded-mode fallback invocations")
                .register(this.registry);

        this.tasksQueuedCounter = Counter.builder("recommendation.tasks.queued.total")
                .description("Total background recommendation tasks queued")
                .register(this.registry);

        this.tasksCompletedCounter = Counter.builder("recommendation.tasks.completed.total")
                .description("Total background recommendation tasks successfully completed")
                .register(this.registry);

        this.tasksFailedCounter = Counter.builder("recommendation.tasks.failed.total")
                .description("Total background recommendation tasks failed")
                .register(this.registry);

        this.redisCommandFailuresCounter = Counter.builder("recommendation.redis.command_failures.total")
                .description("Total Redis command failures detected")
                .register(this.registry);

        this.dbSlowQueriesCounter = Counter.builder("recommendation.database.slow_queries.total")
                .description("Total slow database queries detected during recommendation operations")
                .register(this.registry);

        this.registry.gauge("recommendation.tasks.pending.current", pendingTasksGauge);
        this.registry.gauge("recommendation.circuit_breaker.state", circuitBreakerStatusGauge);
    }

    public void recordRequest(String category) {
        String catKey = normalize(category);
        requestCounters.computeIfAbsent(catKey, k ->
                Counter.builder("recommendation.requests.total")
                        .tag("category", k)
                        .description("Total recommendation API requests")
                        .register(this.registry)
        ).increment();
    }

    public void recordCacheHit(String category) {
        String catKey = normalize(category);
        cacheHitCounters.computeIfAbsent(catKey, k ->
                Counter.builder("recommendation.cache.hits.total")
                        .tag("category", k)
                        .description("Total recommendation cache hits")
                        .register(this.registry)
        ).increment();
    }

    public void recordCacheMiss(String category) {
        String catKey = normalize(category);
        cacheMissCounters.computeIfAbsent(catKey, k ->
                Counter.builder("recommendation.cache.misses.total")
                        .tag("category", k)
                        .description("Total recommendation cache misses")
                        .register(this.registry)
        ).increment();
    }

    public void recordCacheError() {
        cacheErrorsCounter.increment();
    }

    public void recordFallback() {
        fallbackCounter.increment();
    }

    public void recordComputationDuration(String category, Duration duration) {
        String catKey = normalize(category);
        computationTimers.computeIfAbsent(catKey, k ->
                Timer.builder("recommendation.computation.duration")
                        .tag("category", k)
                        .description("Latency distribution of recommendation computation")
                        .publishPercentiles(0.5, 0.95, 0.99)
                        .register(this.registry)
        ).record(duration);
    }

    public void recordEmptyResult(String category) {
        String catKey = normalize(category);
        emptyResultCounters.computeIfAbsent(catKey, k ->
                Counter.builder("recommendation.empty_results.total")
                        .tag("category", k)
                        .description("Total empty recommendation responses (natural lack of match)")
                        .register(this.registry)
        ).increment();
    }

    public void recordError(String category, String errorType) {
        String catKey = normalize(category);
        String errKey = errorType != null ? errorType.trim().toLowerCase() : "unknown";
        errorCounters.computeIfAbsent(catKey + ":" + errKey, k ->
                Counter.builder("recommendation.errors.total")
                        .tag("category", catKey)
                        .tag("error_type", errKey)
                        .description("Total recommendation technical exceptions and failures")
                        .register(this.registry)
        ).increment();
    }

    public void recordRedisCommandFailure() {
        if (redisCommandFailuresCounter != null) {
            redisCommandFailuresCounter.increment();
        }
    }

    public void recordDbSlowQuery() {
        if (dbSlowQueriesCounter != null) {
            dbSlowQueriesCounter.increment();
        }
    }

    public com.hyrrapp.modules.recommendation.metrics.dto.RecommendationOperationalSummaryDto getOperationalSummary() {
        double hits = cacheHitCounters.values().stream().mapToDouble(Counter::count).sum();
        double misses = cacheMissCounters.values().stream().mapToDouble(Counter::count).sum();
        double totalCacheOps = hits + misses;
        double hitRatio = totalCacheOps > 0 ? (hits / totalCacheOps) : 1.0;

        double totalReqs = requestCounters.values().stream().mapToDouble(Counter::count).sum();
        double totalErrors = errorCounters.values().stream().mapToDouble(Counter::count).sum();

        Map<String, Double> reqsByCat = new HashMap<>();
        requestCounters.forEach((k, v) -> reqsByCat.put(k, v.count()));

        Map<String, Double> emptyByCat = new HashMap<>();
        emptyResultCounters.forEach((k, v) -> emptyByCat.put(k, v.count()));

        int cbCode = circuitBreakerStatusGauge.get();
        String cbName = switch (cbCode) {
            case 1 -> "HALF_OPEN";
            case 2 -> "OPEN";
            default -> "CLOSED";
        };

        return com.hyrrapp.modules.recommendation.metrics.dto.RecommendationOperationalSummaryDto.builder()
                .timestamp(java.time.LocalDateTime.now())
                .subsystem("RECOMMENDATION_ENGINE")
                .operationalStatus(cbCode == 2 ? "DEGRADED" : "OPERATIONAL")
                .totalRequests(totalReqs)
                .requestsByCategory(reqsByCat)
                .totalErrors(totalErrors)
                .emptyResultsByCategory(emptyByCat)
                .cacheHitsTotal(hits)
                .cacheMissesTotal(misses)
                .cacheHitRatio(Math.round(hitRatio * 1000.0) / 1000.0)
                .cacheErrorsTotal(cacheErrorsCounter.count())
                .fallbackInvocationsTotal(fallbackCounter.count())
                .redisCommandFailuresTotal(redisCommandFailuresCounter != null ? redisCommandFailuresCounter.count() : 0.0)
                .tasksQueuedTotal(tasksQueuedCounter.count())
                .tasksCompletedTotal(tasksCompletedCounter.count())
                .tasksFailedTotal(tasksFailedCounter.count())
                .currentPendingTasks(pendingTasksGauge.get())
                .circuitBreakerStateCode(cbCode)
                .circuitBreakerStateName(cbName)
                .slowQueriesTotal(dbSlowQueriesCounter != null ? dbSlowQueriesCounter.count() : 0.0)
                .build();
    }

    public void recordTaskQueued() {
        tasksQueuedCounter.increment();
        pendingTasksGauge.incrementAndGet();
    }

    public void recordTaskCompleted(String taskType, Duration duration) {
        tasksCompletedCounter.increment();
        pendingTasksGauge.updateAndGet(curr -> Math.max(0, curr - 1));
        if (taskType != null && duration != null) {
            taskTimers.computeIfAbsent(taskType, k ->
                    Timer.builder("recommendation.tasks.duration")
                            .tag("task_type", k)
                            .description("Latency of recommendation background task execution")
                            .publishPercentiles(0.5, 0.95, 0.99)
                            .register(this.registry)
            ).record(duration);
        }
    }

    public void recordTaskFailed() {
        tasksFailedCounter.increment();
        pendingTasksGauge.updateAndGet(curr -> Math.max(0, curr - 1));
    }

    public void setCircuitBreakerState(RecommendationCircuitBreaker.State state) {
        if (state == null) return;
        switch (state) {
            case CLOSED -> circuitBreakerStatusGauge.set(0);
            case HALF_OPEN -> circuitBreakerStatusGauge.set(1);
            case OPEN -> circuitBreakerStatusGauge.set(2);
        }
    }

    public MeterRegistry getRegistry() {
        return registry;
    }

    private String normalize(String category) {
        return category != null ? category.trim().toLowerCase() : "general";
    }
}

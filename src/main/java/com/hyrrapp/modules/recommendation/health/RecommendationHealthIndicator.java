package com.hyrrapp.modules.recommendation.health;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics;
import com.hyrrapp.modules.recommendation.resilience.RecommendationCircuitBreaker;
import com.hyrrapp.modules.recommendation.resilience.RecommendationResilienceService;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskStatus;
import com.hyrrapp.modules.recommendation.scheduler.repository.RecommendationBackgroundTaskRepository;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise Production Health Indicator for the HirrApp Recommendation Engine (Module 39).
 * Integrates with Spring Boot Actuator (/actuator/health) to provide real-time liveness,
 * readiness, subsystem diagnostics, circuit breaker state tracking, and graceful degradation reporting.
 */
@Component("recommendation")
@Slf4j
public class RecommendationHealthIndicator implements HealthIndicator {

    private final ObjectProvider<RecommendationConfigService> configServiceProvider;
    private final ObjectProvider<RecommendationResilienceService> resilienceServiceProvider;
    private final ObjectProvider<RecommendationBackgroundTaskRepository> taskRepositoryProvider;
    private final ObjectProvider<RecommendationOperationalMetrics> operationalMetricsProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;

    @Value("${app.redis.enabled:false}")
    private boolean redisEnabled;

    public RecommendationHealthIndicator(
            ObjectProvider<RecommendationConfigService> configServiceProvider,
            ObjectProvider<RecommendationResilienceService> resilienceServiceProvider,
            ObjectProvider<RecommendationBackgroundTaskRepository> taskRepositoryProvider,
            ObjectProvider<RecommendationOperationalMetrics> operationalMetricsProvider,
            ObjectProvider<CacheService> cacheServiceProvider) {
        this.configServiceProvider = configServiceProvider;
        this.resilienceServiceProvider = resilienceServiceProvider;
        this.taskRepositoryProvider = taskRepositoryProvider;
        this.operationalMetricsProvider = operationalMetricsProvider;
        this.cacheServiceProvider = cacheServiceProvider;
    }

    @Override
    public Health health() {
        try {
            boolean engineEnabled = true;
            RecommendationConfigService configService = configServiceProvider.getIfAvailable();
            if (configService != null) {
                engineEnabled = configService.isEngineEnabled(null);
            }

            // 1. Evaluate Circuit Breakers
            Map<String, Object> circuitBreakersSummary = new HashMap<>();
            boolean anyCircuitOpen = false;
            RecommendationResilienceService resilienceService = resilienceServiceProvider.getIfAvailable();
            if (resilienceService != null) {
                Collection<RecommendationCircuitBreaker> breakers = resilienceService.getAllCircuitBreakers();
                for (RecommendationCircuitBreaker cb : breakers) {
                    Map<String, Object> cbDetail = Map.of(
                            "state", cb.getState().name(),
                            "failureThreshold", cb.getFailureThreshold()
                    );
                    circuitBreakersSummary.put(cb.getName(), cbDetail);
                    if (cb.getState() == RecommendationCircuitBreaker.State.OPEN) {
                        anyCircuitOpen = true;
                    }
                }
            }

            // 2. Evaluate Background Task Processing
            Map<String, Object> taskSummary = new HashMap<>();
            long queuedTasks = 0;
            long failedTasks = 0;
            long runningTasks = 0;
            RecommendationBackgroundTaskRepository taskRepo = taskRepositoryProvider.getIfAvailable();
            if (taskRepo != null) {
                queuedTasks = taskRepo.countByStatus(RecommendationTaskStatus.QUEUED);
                runningTasks = taskRepo.countByStatus(RecommendationTaskStatus.RUNNING);
                failedTasks = taskRepo.countByStatus(RecommendationTaskStatus.FAILED);
                long retryWait = taskRepo.countByStatus(RecommendationTaskStatus.RETRY_WAIT);

                taskSummary.put("queued", queuedTasks);
                taskSummary.put("running", runningTasks);
                taskSummary.put("failed", failedTasks);
                taskSummary.put("retryWait", retryWait);
            }

            boolean taskBacklogDegraded = queuedTasks > 500;

            // 3. Evaluate Redis Cache & Fallback State (Graceful degradation awareness)
            Map<String, Object> redisSummary = new HashMap<>();
            boolean redisDegraded = false;
            CacheService cacheService = cacheServiceProvider.getIfAvailable();
            if (!redisEnabled) {
                redisSummary.put("enabled", false);
                redisSummary.put("mode", "IN_MEMORY_FALLBACK");
                redisSummary.put("status", "UP");
            } else if (cacheService != null) {
                boolean available = cacheService.isAvailable();
                redisSummary.put("enabled", true);
                redisSummary.put("mode", "DISTRIBUTED_REDIS");
                redisSummary.put("status", available ? "UP" : "DEGRADED");
                redisSummary.put("fallbackActive", !available);
                if (!available) {
                    redisDegraded = true;
                }
            } else {
                redisSummary.put("enabled", true);
                redisSummary.put("status", "UNKNOWN");
            }

            // 4. Resolve Subsystem Overall Health
            boolean isDegraded = anyCircuitOpen || taskBacklogDegraded || redisDegraded;
            Health.Builder builder = isDegraded ? Health.status("DEGRADED") : Health.up();

            return builder
                    .withDetail("subsystem", "RECOMMENDATION_ENGINE")
                    .withDetail("engineEnabled", engineEnabled)
                    .withDetail("status", isDegraded ? "DEGRADED" : "OPERATIONAL")
                    .withDetail("circuitBreakers", circuitBreakersSummary)
                    .withDetail("tasks", taskSummary)
                    .withDetail("redisCache", redisSummary)
                    .withDetail("degradedReason", resolveDegradedReason(anyCircuitOpen, taskBacklogDegraded, redisDegraded))
                    .build();

        } catch (Exception ex) {
            log.error("Recommendation subsystem health check failed: {}", ex.getMessage(), ex);
            return Health.down(ex)
                    .withDetail("subsystem", "RECOMMENDATION_ENGINE")
                    .withDetail("error", "Health check execution exception: " + ex.getMessage())
                    .build();
        }
    }

    private String resolveDegradedReason(boolean circuitOpen, boolean taskBacklog, boolean redisDown) {
        if (!circuitOpen && !taskBacklog && !redisDown) {
            return "NONE";
        }
        StringBuilder sb = new StringBuilder();
        if (circuitOpen) sb.append("CIRCUIT_BREAKER_OPEN; ");
        if (taskBacklog) sb.append("HIGH_BACKGROUND_TASK_BACKLOG; ");
        if (redisDown) sb.append("REDIS_FALLBACK_ACTIVE; ");
        return sb.toString().trim();
    }
}

package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.health.RecommendationHealthIndicator;
import com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics;
import com.hyrrapp.modules.recommendation.metrics.dto.RecommendationOperationalSummaryDto;
import com.hyrrapp.modules.recommendation.resilience.RecommendationCircuitBreaker;
import com.hyrrapp.modules.recommendation.resilience.RecommendationResilienceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise Observability & SRE Controller for Recommendation Engine (Module 39).
 * Exposes verified operational metrics, subsystem health checks, and circuit-breaker management
 * strictly restricted to authorized administrators (ADMIN, SUPER_ADMIN).
 */
@RestController
@RequestMapping("/api/v1/recommendations/observability")
@RequiredArgsConstructor
@Slf4j
public class RecommendationObservabilityController {

    private final RecommendationOperationalMetrics operationalMetrics;
    private final RecommendationHealthIndicator healthIndicator;
    private final RecommendationResilienceService resilienceService;

    /**
     * Retrieves aggregated operational telemetry summary: request counters, cache hit rates,
     * fallback invocations, background task queues, and circuit breaker status.
     */
    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecommendationOperationalSummaryDto>> getOperationalSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Operational metrics summary requested by admin: {}", principal != null ? principal.getUsername() : "system");
        RecommendationOperationalSummaryDto summary = operationalMetrics.getOperationalSummary();
        return ResponseEntity.ok(ApiResponse.success("Operational telemetry summary retrieved successfully", summary));
    }

    /**
     * Retrieves deep subsystem health assessment with circuit breaker, task queue, and Redis fallback diagnostics.
     */
    @GetMapping("/health")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDetailedHealth(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Subsystem health check requested by admin: {}", principal != null ? principal.getUsername() : "system");
        org.springframework.boot.health.contributor.Health health = healthIndicator.health();
        Map<String, Object> details = new HashMap<>(health.getDetails());
        details.put("healthStatus", health.getStatus().getCode());
        return ResponseEntity.ok(ApiResponse.success("Recommendation subsystem health retrieved successfully", details));
    }

    /**
     * Resets all circuit breakers back to CLOSED (HEALTHY) state.
     */
    @PostMapping("/circuit-breakers/reset")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, String>>> resetCircuitBreakers(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String name) {
        log.info("Circuit breaker reset requested by admin: {}, target: {}", 
                principal != null ? principal.getUsername() : "system", name != null ? name : "ALL");

        if (name != null && !name.isBlank()) {
            RecommendationCircuitBreaker cb = resilienceService.getCircuitBreaker(name);
            cb.reset();
            operationalMetrics.setCircuitBreakerState(RecommendationCircuitBreaker.State.CLOSED);
            return ResponseEntity.ok(ApiResponse.success("Circuit breaker reset successfully", 
                    Map.of(name, RecommendationCircuitBreaker.State.CLOSED.name())));
        } else {
            resilienceService.resetAllCircuitBreakers();
            operationalMetrics.setCircuitBreakerState(RecommendationCircuitBreaker.State.CLOSED);
            return ResponseEntity.ok(ApiResponse.success("All circuit breakers reset successfully", 
                    Map.of("status", "ALL_CLOSED")));
        }
    }

    /**
     * Manually trips a designated circuit breaker to OPEN (DEGRADED) for SRE disaster recovery and resilience testing.
     */
    @PostMapping("/circuit-breakers/{name}/trip")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, String>>> tripCircuitBreaker(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String name) {
        log.warn("Circuit breaker trip forced by admin: {}, target: {}", 
                principal != null ? principal.getUsername() : "system", name);

        RecommendationCircuitBreaker cb = resilienceService.getCircuitBreaker(name);
        cb.trip();
        operationalMetrics.setCircuitBreakerState(RecommendationCircuitBreaker.State.OPEN);
        return ResponseEntity.ok(ApiResponse.success("Circuit breaker tripped to OPEN", 
                Map.of(name, RecommendationCircuitBreaker.State.OPEN.name())));
    }
}

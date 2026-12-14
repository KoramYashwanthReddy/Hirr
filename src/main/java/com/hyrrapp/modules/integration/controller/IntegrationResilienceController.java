package com.hyrrapp.modules.integration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.resilience.CircuitBreakerMetricsDto;
import com.hyrrapp.modules.integration.resilience.IntegrationCircuitBreaker;
import com.hyrrapp.modules.integration.resilience.IntegrationCircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Enterprise Resilience and Circuit Breaker Observability Controller.
 * Provides administrators and operations teams with visibility into outbound
 * circuit breakers, failure thresholds, half-open trial stats, and administrative reset.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/resilience")
@RequiredArgsConstructor
public class IntegrationResilienceController {

    private final IntegrationCircuitBreakerRegistry circuitBreakerRegistry;

    /**
     * Lists all active integration circuit breakers and their real-time state.
     */
    @GetMapping("/circuits")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<List<CircuitBreakerMetricsDto>>> listCircuitBreakers(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<CircuitBreakerMetricsDto> metrics = circuitBreakerRegistry.getAll().stream()
                .map(IntegrationCircuitBreaker::getMetrics)
                .collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success("Circuit breaker states retrieved successfully", metrics));
    }

    /**
     * Retrieves status and metrics for a specific circuit breaker.
     */
    @GetMapping("/circuits/{key}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<CircuitBreakerMetricsDto>> getCircuitBreaker(
            @PathVariable String key,
            @AuthenticationPrincipal UserPrincipal principal) {
        IntegrationCircuitBreaker cb = circuitBreakerRegistry.get(key);
        if (cb == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(ApiResponse.success("Circuit breaker metrics retrieved", cb.getMetrics()));
    }

    /**
     * Manually resets a specific circuit breaker back to CLOSED.
     */
    @PostMapping("/circuits/{key}/reset")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> resetCircuitBreaker(
            @PathVariable String key,
            @AuthenticationPrincipal UserPrincipal principal) {
        boolean reset = circuitBreakerRegistry.reset(key);
        if (!reset) {
            return ResponseEntity.notFound().build();
        }
        log.info("Administrator [{}] reset circuit breaker [{}]", principal.getUsername(), key);
        return ResponseEntity.ok(ApiResponse.success("Circuit breaker reset successfully", Map.of("key", key, "status", "CLOSED")));
    }

    /**
     * Manually trips a specific circuit breaker to OPEN (emergency isolation).
     */
    @PostMapping("/circuits/{key}/trip")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> tripCircuitBreaker(
            @PathVariable String key,
            @AuthenticationPrincipal UserPrincipal principal) {
        boolean tripped = circuitBreakerRegistry.trip(key);
        if (!tripped) {
            return ResponseEntity.notFound().build();
        }
        log.warn("Administrator [{}] tripped circuit breaker [{}] to OPEN", principal.getUsername(), key);
        return ResponseEntity.ok(ApiResponse.success("Circuit breaker tripped to OPEN", Map.of("key", key, "status", "OPEN")));
    }
}

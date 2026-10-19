package com.hyrrapp.modules.recommendation.observability;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.RecommendationObservabilityController;
import com.hyrrapp.modules.recommendation.health.RecommendationHealthIndicator;
import com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics;
import com.hyrrapp.modules.recommendation.metrics.dto.RecommendationOperationalSummaryDto;
import com.hyrrapp.modules.recommendation.resilience.RecommendationCircuitBreaker;
import com.hyrrapp.modules.recommendation.resilience.RecommendationResilienceService;
import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskStatus;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import com.hyrrapp.modules.recommendation.scheduler.repository.RecommendationBackgroundTaskRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 39: Recommendation Engine Monitoring & Observability Test Suite")
public class RecommendationObservabilityModule39Test {

    @Autowired
    private RecommendationOperationalMetrics operationalMetrics;

    @Autowired
    private RecommendationHealthIndicator healthIndicator;

    @Autowired
    private RecommendationResilienceService resilienceService;

    @Autowired
    private RecommendationBackgroundTaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecommendationObservabilityController observabilityController;

    private UserPrincipal adminPrincipal;
    private UserPrincipal regularUserPrincipal;

    @BeforeEach
    void setUp() {
        resilienceService.resetAllCircuitBreakers();

        User adminUser = User.builder()
                .firstName("Sre")
                .lastName("Admin")
                .email("sre_admin_" + UUID.randomUUID() + "@hyrrapp.com")
                .password("SecuredAdminPass123!")
                .role(Role.ADMIN)
                .active(true)
                .build();
        adminUser = userRepository.save(adminUser);
        adminPrincipal = UserPrincipal.create(adminUser);

        User normalUser = User.builder()
                .firstName("Candidate")
                .lastName("User")
                .email("candidate_user_" + UUID.randomUUID() + "@hyrrapp.com")
                .password("SecuredUserPass123!")
                .role(Role.USER)
                .active(true)
                .build();
        normalUser = userRepository.save(normalUser);
        regularUserPrincipal = UserPrincipal.create(normalUser);
    }

    @Test
    @DisplayName("Health Check: Reports UP and OPERATIONAL under healthy conditions")
    void testHealthIndicatorHealthyState() {
        Health health = healthIndicator.health();

        assertThat(health).isNotNull();
        assertThat(health.getStatus().getCode()).isEqualTo("UP");
        assertThat(health.getDetails()).containsEntry("subsystem", "RECOMMENDATION_ENGINE");
        assertThat(health.getDetails()).containsEntry("status", "OPERATIONAL");
        assertThat(health.getDetails()).containsEntry("degradedReason", "NONE");

        // Verify circuit breakers report healthy CLOSED
        @SuppressWarnings("unchecked")
        Map<String, Object> cbDetails = (Map<String, Object>) health.getDetails().get("circuitBreakers");
        assertThat(cbDetails).isNotNull();
        for (Object val : cbDetails.values()) {
            @SuppressWarnings("unchecked")
            Map<String, Object> detail = (Map<String, Object>) val;
            assertThat(detail.get("state")).isEqualTo("CLOSED");
        }
    }

    @Test
    @DisplayName("Health Check: Transitions to DEGRADED when Circuit Breaker trips to OPEN")
    void testHealthIndicatorDegradedWhenCircuitBreakerOpen() {
        // Manually trip candidate discovery circuit breaker
        RecommendationCircuitBreaker cb = resilienceService.getCircuitBreaker("candidate-discovery");
        cb.trip();
        operationalMetrics.setCircuitBreakerState(RecommendationCircuitBreaker.State.OPEN);

        Health health = healthIndicator.health();

        assertThat(health).isNotNull();
        assertThat(health.getStatus().getCode()).isEqualTo("DEGRADED");
        assertThat(health.getDetails().get("status")).isEqualTo("DEGRADED");
        assertThat((String) health.getDetails().get("degradedReason")).contains("CIRCUIT_BREAKER_OPEN");

        // Recovery: Reset circuit breaker and verify transition back to UP
        cb.reset();
        operationalMetrics.setCircuitBreakerState(RecommendationCircuitBreaker.State.CLOSED);

        Health recoveredHealth = healthIndicator.health();
        assertThat(recoveredHealth.getStatus().getCode()).isEqualTo("UP");
        assertThat(recoveredHealth.getDetails().get("status")).isEqualTo("OPERATIONAL");
    }

    @Test
    @DisplayName("Health Check: Accurately reflects background task counts without breaking on empty queue")
    void testHealthIndicatorBackgroundTaskTracking() {
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .taskId("rec-task-" + UUID.randomUUID())
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .status(RecommendationTaskStatus.QUEUED)
                .userId(adminPrincipal.getId())
                .scheduledAt(LocalDateTime.now())
                .attempts(0)
                .maxAttempts(3)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        taskRepository.save(task);

        Health health = healthIndicator.health();
        assertThat(health).isNotNull();

        @SuppressWarnings("unchecked")
        Map<String, Object> tasks = (Map<String, Object>) health.getDetails().get("tasks");
        assertThat(tasks).isNotNull();
        long queued = ((Number) tasks.get("queued")).longValue();
        assertThat(queued).isGreaterThanOrEqualTo(1L);
    }

    @Test
    @DisplayName("Metrics: Accurately records requests, timers, cache hits/misses, and empty results")
    void testOperationalMetricsRecordingAndSummary() {
        String category = "JOB_MATCHING";

        // Record operations
        operationalMetrics.recordRequest(category);
        operationalMetrics.recordRequest(category);
        operationalMetrics.recordCacheHit(category);
        operationalMetrics.recordCacheMiss(category);
        operationalMetrics.recordComputationDuration(category, Duration.ofMillis(85));
        operationalMetrics.recordEmptyResult(category);
        operationalMetrics.recordError(category, "DATABASE_TIMEOUT");
        operationalMetrics.recordFallback();
        operationalMetrics.recordRedisCommandFailure();
        operationalMetrics.recordDbSlowQuery();

        RecommendationOperationalSummaryDto summary = operationalMetrics.getOperationalSummary();

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalRequests()).isGreaterThanOrEqualTo(2.0);
        assertThat(summary.getRequestsByCategory()).containsKey(category.toLowerCase());
        assertThat(summary.getCacheHitsTotal()).isGreaterThanOrEqualTo(1.0);
        assertThat(summary.getCacheMissesTotal()).isGreaterThanOrEqualTo(1.0);
        assertThat(summary.getCacheHitRatio()).isBetween(0.0, 1.0);
        assertThat(summary.getEmptyResultsByCategory()).containsKey(category.toLowerCase());
        assertThat(summary.getTotalErrors()).isGreaterThanOrEqualTo(1.0);
        assertThat(summary.getFallbackInvocationsTotal()).isGreaterThanOrEqualTo(1.0);
        assertThat(summary.getRedisCommandFailuresTotal()).isGreaterThanOrEqualTo(1.0);
        assertThat(summary.getSlowQueriesTotal()).isGreaterThanOrEqualTo(1.0);
        assertThat(summary.getOperationalStatus()).isIn("OPERATIONAL", "DEGRADED");
    }

    @Test
    @DisplayName("Metrics: Gauge correctly tracks circuit breaker state codes (0=CLOSED, 1=HALF_OPEN, 2=OPEN)")
    void testCircuitBreakerStateGaugeTracking() {
        operationalMetrics.setCircuitBreakerState(RecommendationCircuitBreaker.State.CLOSED);
        RecommendationOperationalSummaryDto summaryClosed = operationalMetrics.getOperationalSummary();
        assertThat(summaryClosed.getCircuitBreakerStateCode()).isEqualTo(0);
        assertThat(summaryClosed.getCircuitBreakerStateName()).isEqualTo("CLOSED");

        operationalMetrics.setCircuitBreakerState(RecommendationCircuitBreaker.State.HALF_OPEN);
        RecommendationOperationalSummaryDto summaryHalfOpen = operationalMetrics.getOperationalSummary();
        assertThat(summaryHalfOpen.getCircuitBreakerStateCode()).isEqualTo(1);
        assertThat(summaryHalfOpen.getCircuitBreakerStateName()).isEqualTo("HALF_OPEN");

        operationalMetrics.setCircuitBreakerState(RecommendationCircuitBreaker.State.OPEN);
        RecommendationOperationalSummaryDto summaryOpen = operationalMetrics.getOperationalSummary();
        assertThat(summaryOpen.getCircuitBreakerStateCode()).isEqualTo(2);
        assertThat(summaryOpen.getCircuitBreakerStateName()).isEqualTo("OPEN");

        // Restore
        operationalMetrics.setCircuitBreakerState(RecommendationCircuitBreaker.State.CLOSED);
    }

    @Test
    @DisplayName("SRE Controller: Observability summary endpoint returns 200 OK for ADMIN and rejects non-admin")
    void testObservabilitySummaryEndpoint() {
        // 1. Authorized ADMIN access
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        adminPrincipal, null, adminPrincipal.getAuthorities()
                )
        );

        ResponseEntity<ApiResponse<RecommendationOperationalSummaryDto>> response =
                observabilityController.getOperationalSummary(adminPrincipal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData()).isNotNull();
        assertThat(response.getBody().getData().getSubsystem()).isEqualTo("RECOMMENDATION_ENGINE");

        // 2. Unauthorized regular user RBAC rejection
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        regularUserPrincipal, null, regularUserPrincipal.getAuthorities()
                )
        );

        assertThrows(AccessDeniedException.class, () -> {
            observabilityController.getOperationalSummary(regularUserPrincipal);
        });
    }

    @Test
    @DisplayName("SRE Controller: Subsystem health endpoint returns 200 OK for ADMIN and rejects non-admin")
    void testObservabilityHealthEndpoint() {
        // 1. Authorized ADMIN access
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        adminPrincipal, null, adminPrincipal.getAuthorities()
                )
        );

        ResponseEntity<ApiResponse<Map<String, Object>>> response =
                observabilityController.getDetailedHealth(adminPrincipal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData()).containsKey("healthStatus");
        assertThat(response.getBody().getData()).containsKey("circuitBreakers");
        assertThat(response.getBody().getData()).containsKey("redisCache");

        // 2. Unauthorized regular user RBAC rejection
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        regularUserPrincipal, null, regularUserPrincipal.getAuthorities()
                )
        );

        assertThrows(AccessDeniedException.class, () -> {
            observabilityController.getDetailedHealth(regularUserPrincipal);
        });
    }

    @Test
    @DisplayName("SRE Controller: Manual circuit breaker reset and trip operations succeed for ADMIN and reject non-admin")
    void testCircuitBreakerResetAndTripEndpoints() {
        String cbName = "job-recommendations";

        // Authorized ADMIN access
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        adminPrincipal, null, adminPrincipal.getAuthorities()
                )
        );

        // 1. Trip circuit breaker
        ResponseEntity<ApiResponse<Map<String, String>>> tripResp =
                observabilityController.tripCircuitBreaker(adminPrincipal, cbName);
        assertThat(tripResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(tripResp.getBody().getData().get(cbName)).isEqualTo("OPEN");

        RecommendationCircuitBreaker cb = resilienceService.getCircuitBreaker(cbName);
        assertThat(cb.getState()).isEqualTo(RecommendationCircuitBreaker.State.OPEN);

        // 2. Reset circuit breaker
        ResponseEntity<ApiResponse<Map<String, String>>> resetResp =
                observabilityController.resetCircuitBreakers(adminPrincipal, cbName);
        assertThat(resetResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resetResp.getBody().getData().get(cbName)).isEqualTo("CLOSED");
        assertThat(cb.getState()).isEqualTo(RecommendationCircuitBreaker.State.CLOSED);

        // 3. Unauthorized regular user RBAC rejection
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        regularUserPrincipal, null, regularUserPrincipal.getAuthorities()
                )
        );

        assertThrows(AccessDeniedException.class, () -> {
            observabilityController.tripCircuitBreaker(regularUserPrincipal, cbName);
        });
    }

    @Test
    @DisplayName("Data Privacy: Observability telemetry does not expose candidate PII or credentials")
    void testObservabilitySanitization() {
        RecommendationOperationalSummaryDto summary = operationalMetrics.getOperationalSummary();
        String jsonRepresentation = summary.toString();

        assertThat(jsonRepresentation).doesNotContain("password");
        assertThat(jsonRepresentation).doesNotContain("secret");
        assertThat(jsonRepresentation).doesNotContain("token");
        assertThat(jsonRepresentation).doesNotContain("resume");
        assertThat(jsonRepresentation).doesNotContain("candidateEmail");
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }
}

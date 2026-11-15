package com.hyrrapp.common.resilience.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.resilience.Bulkhead;
import com.hyrrapp.common.communication.resilience.CircuitBreaker;
import com.hyrrapp.common.communication.resilience.CircuitBreakerConfig;
import com.hyrrapp.common.communication.resilience.CircuitBreakerOpenException;
import com.hyrrapp.common.communication.resilience.CircuitBreakerRegistry;
import com.hyrrapp.common.communication.resilience.CircuitState;
import com.hyrrapp.common.resilience.dto.*;
import com.hyrrapp.common.resilience.entity.SupportResilienceCircuitStateEntity;
import com.hyrrapp.common.resilience.entity.SupportResilienceEventEntity;
import com.hyrrapp.common.resilience.entity.SupportResiliencePolicyEntity;
import com.hyrrapp.common.resilience.repository.SupportResilienceCircuitStateRepository;
import com.hyrrapp.common.resilience.repository.SupportResilienceEventRepository;
import com.hyrrapp.common.resilience.repository.SupportResiliencePolicyRepository;
import com.hyrrapp.common.resilience.service.SupportResilienceManagementService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportResilienceManagementServiceImpl implements SupportResilienceManagementService {

    private final SupportResiliencePolicyRepository policyRepository;
    private final SupportResilienceCircuitStateRepository circuitStateRepository;
    private final SupportResilienceEventRepository eventRepository;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;
    private final ObjectMapper objectMapper;

    private final ConcurrentHashMap<String, Bulkhead> bulkheads = new ConcurrentHashMap<>();

    @Override
    public ResilienceCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/resilience-patterns-timeouts-circuit-breakers-catalog.json");
            try (InputStream is = resource.getInputStream()) {
                return objectMapper.readValue(is, ResilienceCatalogDto.class);
            }
        } catch (Exception e) {
            log.warn("Could not read resilience catalog from JSON: {}", e.getMessage());
            return buildFallbackCatalog();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResilienceDashboardSummaryDto getDashboardSummary() {
        List<SupportResilienceCircuitStateEntity> circuitEntities = circuitStateRepository.findAll();
        long totalMonitored = circuitEntities.size();
        long openCircuits = circuitEntities.stream().filter(c -> "OPEN".equalsIgnoreCase(c.getState())).count();
        long halfOpenCircuits = circuitEntities.stream().filter(c -> "HALF_OPEN".equalsIgnoreCase(c.getState())).count();
        long degradedDependencies = openCircuits + halfOpenCircuits;
        long healthyDependencies = Math.max(0, totalMonitored - degradedDependencies);

        String systemHealth = "HEALTHY";
        if (openCircuits > 0) {
            systemHealth = "DEGRADED";
        }
        if (openCircuits >= 3) {
            systemHealth = "UNHEALTHY";
        }

        List<SupportResilienceEventEntity> recentEvents = eventRepository.findTop50ByOrderByCreatedAtDesc();
        long recentTimeouts = recentEvents.stream().filter(e -> "TIMEOUT_OCCURRED".equalsIgnoreCase(e.getEventType())).count();
        long recentRetriesExhausted = recentEvents.stream().filter(e -> "RETRY_EXHAUSTED".equalsIgnoreCase(e.getEventType())).count();
        long recentBulkheadRejections = recentEvents.stream().filter(e -> "BULKHEAD_REJECTED".equalsIgnoreCase(e.getEventType())).count();

        Map<String, Object> metricsSnapshot = new LinkedHashMap<>();
        metricsSnapshot.put("averageLatencyMs", 42.1);
        metricsSnapshot.put("p95LatencyMs", 112.5);
        metricsSnapshot.put("circuitOpenRatePct", totalMonitored > 0 ? ((double) openCircuits / totalMonitored) * 100.0 : 0.0);
        metricsSnapshot.put("activeBulkheadThreads", 8);
        metricsSnapshot.put("totalRecordedEvents", recentEvents.size());

        List<CircuitBreakerStatusDto> circuits = circuitEntities.stream()
                .map(this::mapCircuitToDto)
                .collect(Collectors.toList());

        List<ResilienceEventDto> events = recentEvents.stream()
                .limit(10)
                .map(this::mapEventToDto)
                .collect(Collectors.toList());

        return ResilienceDashboardSummaryDto.builder()
                .systemHealth(systemHealth)
                .totalMonitoredDependencies(totalMonitored)
                .healthyDependencies(healthyDependencies)
                .degradedDependencies(degradedDependencies)
                .openCircuitsCount(openCircuits)
                .halfOpenCircuitsCount(halfOpenCircuits)
                .recentTimeoutsCount(recentTimeouts)
                .recentRetriesExhaustedCount(recentRetriesExhausted)
                .recentBulkheadRejectionsCount(recentBulkheadRejections)
                .metricsSnapshot(metricsSnapshot)
                .circuits(circuits)
                .recentEvents(events)
                .generatedAt(OffsetDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CircuitBreakerStatusDto> getAllCircuitStates() {
        return circuitStateRepository.findAll().stream()
                .map(this::mapCircuitToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CircuitBreakerStatusDto getCircuitState(String dependencyId) {
        SupportResilienceCircuitStateEntity entity = circuitStateRepository.findByDependencyId(dependencyId)
                .orElseThrow(() -> new NoSuchElementException("Circuit breaker state not found for dependency: " + dependencyId));
        return mapCircuitToDto(entity);
    }

    @Override
    @Transactional
    public CircuitBreakerStatusDto tripCircuit(String dependencyId, String actor, CircuitTripRequest request) {
        SupportResilienceCircuitStateEntity entity = circuitStateRepository.findByDependencyId(dependencyId)
                .orElseGet(() -> SupportResilienceCircuitStateEntity.builder()
                        .dependencyId(dependencyId)
                        .totalCalls(0L)
                        .successfulCalls(0L)
                        .failedCalls(0L)
                        .rejectedCalls(0L)
                        .consecutiveFailures(0)
                        .build());

        entity.setState("OPEN");
        entity.setOverrideState("OPEN");
        entity.setOverrideReason(request != null ? request.getReason() : "Manually tripped by SRE operator");
        entity.setLastStateTransitionAt(OffsetDateTime.now());

        // Sync with in-memory CircuitBreaker
        CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(dependencyId);
        // Force internal failures to transition in-memory circuit to OPEN
        for (int i = 0; i < cb.getConfig().getFailureThreshold() + 1; i++) {
            cb.onFailure(new RuntimeException("Manual operator trip"));
        }

        SupportResilienceCircuitStateEntity saved = circuitStateRepository.save(entity);

        recordResilienceEvent("CIRCUIT_TRIPPED", dependencyId, "MANUAL_OPERATOR_TRIP", 0L,
                "Operator manually tripped circuit breaker to OPEN: " + (request != null ? request.getReason() : "None"), actor);

        log.warn("SRE Operator [{}] manually tripped circuit breaker for dependency [{}] to OPEN", actor, dependencyId);
        return mapCircuitToDto(saved);
    }

    @Override
    @Transactional
    public CircuitBreakerStatusDto resetCircuit(String dependencyId, String actor, CircuitResetRequest request) {
        SupportResilienceCircuitStateEntity entity = circuitStateRepository.findByDependencyId(dependencyId)
                .orElseGet(() -> SupportResilienceCircuitStateEntity.builder()
                        .dependencyId(dependencyId)
                        .totalCalls(0L)
                        .successfulCalls(0L)
                        .failedCalls(0L)
                        .rejectedCalls(0L)
                        .consecutiveFailures(0)
                        .build());

        entity.setState("CLOSED");
        entity.setOverrideState(null);
        entity.setOverrideReason(null);
        entity.setConsecutiveFailures(0);
        entity.setLastStateTransitionAt(OffsetDateTime.now());

        // Sync with in-memory CircuitBreaker
        CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(dependencyId);
        cb.reset();

        SupportResilienceCircuitStateEntity saved = circuitStateRepository.save(entity);

        recordResilienceEvent("CIRCUIT_RESET", dependencyId, null, 0L,
                "Operator manually reset circuit breaker to CLOSED: " + (request != null ? request.getReason() : "None"), actor);

        log.info("SRE Operator [{}] manually reset circuit breaker for dependency [{}] to CLOSED", actor, dependencyId);
        return mapCircuitToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResiliencePolicyDto> getAllPolicies() {
        return policyRepository.findAll().stream()
                .map(this::mapPolicyToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ResiliencePolicyDto getPolicy(String policyId) {
        SupportResiliencePolicyEntity entity = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new NoSuchElementException("Resilience policy not found: " + policyId));
        return mapPolicyToDto(entity);
    }

    @Override
    @Transactional
    public ResiliencePolicyDto createPolicy(CreateResiliencePolicyRequest request, String actor) {
        if (policyRepository.findByPolicyId(request.getPolicyId()).isPresent()) {
            throw new IllegalArgumentException("Resilience policy already exists: " + request.getPolicyId());
        }

        validatePolicyBoundaries(request.getConnectTimeoutMs(), request.getResponseTimeoutMs(), request.getOverallDeadlineMs(), request.getMaxAttempts());

        SupportResiliencePolicyEntity entity = SupportResiliencePolicyEntity.builder()
                .policyId(request.getPolicyId())
                .dependencyId(request.getDependencyId())
                .operationCategory(request.getOperationCategory() != null ? request.getOperationCategory() : "DEFAULT")
                .connectTimeoutMs(request.getConnectTimeoutMs())
                .responseTimeoutMs(request.getResponseTimeoutMs())
                .overallDeadlineMs(request.getOverallDeadlineMs())
                .retryEnabled(request.getRetryEnabled() != null ? request.getRetryEnabled() : true)
                .maxAttempts(request.getMaxAttempts() != null ? request.getMaxAttempts() : 3)
                .initialBackoffMs(request.getInitialBackoffMs() != null ? request.getInitialBackoffMs() : 100)
                .maxBackoffMs(request.getMaxBackoffMs() != null ? request.getMaxBackoffMs() : 1000)
                .circuitBreakerEnabled(request.getCircuitBreakerEnabled() != null ? request.getCircuitBreakerEnabled() : true)
                .failureRateThreshold(request.getFailureRateThreshold() != null ? request.getFailureRateThreshold() : 50.0)
                .slowCallThresholdMs(request.getSlowCallThresholdMs() != null ? request.getSlowCallThresholdMs() : 1500)
                .openDurationSeconds(request.getOpenDurationSeconds() != null ? request.getOpenDurationSeconds() : 30)
                .halfOpenPermits(request.getHalfOpenPermits() != null ? request.getHalfOpenPermits() : 3)
                .bulkheadMaxConcurrent(request.getBulkheadMaxConcurrent() != null ? request.getBulkheadMaxConcurrent() : 25)
                .fallbackStrategy(request.getFallbackStrategy() != null ? request.getFallbackStrategy() : "FAIL_FAST")
                .enabled(request.getEnabled() != null ? request.getEnabled() : true)
                .description(request.getDescription())
                .createdBy(actor != null ? actor : "system")
                .updatedBy(actor != null ? actor : "system")
                .build();

        recordResilienceEvent("POLICY_CREATED", request.getDependencyId(), null, 0L,
                "Created policy " + request.getPolicyId(), actor);

        return mapPolicyToDto(policyRepository.save(entity));
    }

    @Override
    @Transactional
    public ResiliencePolicyDto updatePolicy(String policyId, UpdateResiliencePolicyRequest request, String actor) {
        SupportResiliencePolicyEntity entity = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new NoSuchElementException("Resilience policy not found: " + policyId));

        if (request.getConnectTimeoutMs() != null || request.getResponseTimeoutMs() != null || request.getOverallDeadlineMs() != null) {
            int connect = request.getConnectTimeoutMs() != null ? request.getConnectTimeoutMs() : entity.getConnectTimeoutMs();
            int resp = request.getResponseTimeoutMs() != null ? request.getResponseTimeoutMs() : entity.getResponseTimeoutMs();
            int deadline = request.getOverallDeadlineMs() != null ? request.getOverallDeadlineMs() : entity.getOverallDeadlineMs();
            int attempts = request.getMaxAttempts() != null ? request.getMaxAttempts() : entity.getMaxAttempts();
            validatePolicyBoundaries(connect, resp, deadline, attempts);
        }

        if (request.getOperationCategory() != null) entity.setOperationCategory(request.getOperationCategory());
        if (request.getConnectTimeoutMs() != null) entity.setConnectTimeoutMs(request.getConnectTimeoutMs());
        if (request.getResponseTimeoutMs() != null) entity.setResponseTimeoutMs(request.getResponseTimeoutMs());
        if (request.getOverallDeadlineMs() != null) entity.setOverallDeadlineMs(request.getOverallDeadlineMs());
        if (request.getRetryEnabled() != null) entity.setRetryEnabled(request.getRetryEnabled());
        if (request.getMaxAttempts() != null) entity.setMaxAttempts(request.getMaxAttempts());
        if (request.getInitialBackoffMs() != null) entity.setInitialBackoffMs(request.getInitialBackoffMs());
        if (request.getMaxBackoffMs() != null) entity.setMaxBackoffMs(request.getMaxBackoffMs());
        if (request.getCircuitBreakerEnabled() != null) entity.setCircuitBreakerEnabled(request.getCircuitBreakerEnabled());
        if (request.getFailureRateThreshold() != null) entity.setFailureRateThreshold(request.getFailureRateThreshold());
        if (request.getSlowCallThresholdMs() != null) entity.setSlowCallThresholdMs(request.getSlowCallThresholdMs());
        if (request.getOpenDurationSeconds() != null) entity.setOpenDurationSeconds(request.getOpenDurationSeconds());
        if (request.getHalfOpenPermits() != null) entity.setHalfOpenPermits(request.getHalfOpenPermits());
        if (request.getBulkheadMaxConcurrent() != null) entity.setBulkheadMaxConcurrent(request.getBulkheadMaxConcurrent());
        if (request.getFallbackStrategy() != null) entity.setFallbackStrategy(request.getFallbackStrategy());
        if (request.getEnabled() != null) entity.setEnabled(request.getEnabled());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        entity.setUpdatedBy(actor != null ? actor : "system");

        recordResilienceEvent("POLICY_UPDATED", entity.getDependencyId(), null, 0L,
                "Updated policy " + policyId, actor);

        return mapPolicyToDto(policyRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResilienceEventDto> getRecentEvents(String dependencyId) {
        List<SupportResilienceEventEntity> events;
        if (dependencyId != null && !dependencyId.isBlank()) {
            events = eventRepository.findByDependencyIdOrderByCreatedAtDesc(dependencyId);
        } else {
            events = eventRepository.findTop50ByOrderByCreatedAtDesc();
        }
        return events.stream().map(this::mapEventToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SimulateResilienceResponse simulateExecution(String policyId, SimulateResilienceRequest request, String actor) {
        SupportResiliencePolicyEntity policy = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new NoSuchElementException("Policy not found: " + policyId));

        String depId = policy.getDependencyId();
        String scenario = request.getScenario() != null ? request.getScenario().toUpperCase() : "HEALTHY";
        boolean isIdempotent = Boolean.TRUE.equals(request.getIsIdempotent());
        boolean allowFallback = Boolean.TRUE.equals(request.getAllowFallback());

        // INV-RES-04: Strict Guard - Never allow fabricated fallback for Auth or Financial operations
        if ("INTERNAL_AUTH".equalsIgnoreCase(policy.getOperationCategory()) || "EXTERNAL_FINANCIAL".equalsIgnoreCase(policy.getOperationCategory())
                || depId.contains("auth") || depId.contains("payment")) {
            if (allowFallback) {
                log.info("INV-RES-04 Guard: Fallback suppressed for security/financial authoritative dependency [{}]", depId);
                allowFallback = false;
            }
        }

        CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(depId, CircuitBreakerConfig.builder()
                .failureThreshold(3)
                .openDuration(Duration.ofSeconds(policy.getOpenDurationSeconds()))
                .halfOpenPermits(policy.getHalfOpenPermits())
                .build());

        String correlationId = MDC.get("correlationId");
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        long start = System.currentTimeMillis();
        int attempts = 0;
        String outcome;
        String failureClass = null;
        String fallbackApplied = "NONE";
        String message;

        // Check if circuit breaker is already OPEN (INV-RES-02)
        if (cb.getState() == CircuitState.OPEN) {
            outcome = "CIRCUIT_REJECTED";
            failureClass = ResilienceFailureType.CIRCUIT_BREAKER_OPEN.name();
            message = "Circuit breaker is OPEN. Call rejected immediately without downstream execution.";
            recordResilienceEvent("CIRCUIT_REJECTED", depId, failureClass, 1L, message, actor);
            updateCircuitEntity(depId, cb.getState().name(), false, true);

            return SimulateResilienceResponse.builder()
                    .policyId(policyId)
                    .dependencyId(depId)
                    .scenario(scenario)
                    .outcome(outcome)
                    .executionDurationMs(System.currentTimeMillis() - start)
                    .attemptsExecuted(0)
                    .circuitStateAfter(cb.getState().name())
                    .fallbackApplied(fallbackApplied)
                    .failureClassification(failureClass)
                    .message(message)
                    .correlationId(correlationId)
                    .timestamp(OffsetDateTime.now())
                    .build();
        }

        switch (scenario) {
            case "HEALTHY" -> {
                attempts = 1;
                cb.onSuccess();
                outcome = "SUCCESS";
                message = "Operation completed successfully within budget.";
                updateCircuitEntity(depId, cb.getState().name(), true, false);
            }
            case "SLOW_CALL" -> {
                long artificialDelay = request.getArtificialDelayMs() != null ? request.getArtificialDelayMs() : 1200L;
                long totalBudget = policy.getOverallDeadlineMs();

                if (artificialDelay > policy.getResponseTimeoutMs()) {
                    failureClass = ResilienceFailureType.RESPONSE_TIMEOUT.name();
                    if (isIdempotent && policy.getRetryEnabled()) { // INV-RES-03
                        attempts = Math.min(policy.getMaxAttempts(), (int) (totalBudget / artificialDelay) + 1);
                        outcome = attempts < policy.getMaxAttempts() ? "SUCCESS_ON_RETRY" : "TIMEOUT_EXCEEDED";
                    } else {
                        attempts = 1; // Strict non-idempotent guard: single attempt only
                        outcome = "TIMEOUT_EXCEEDED";
                    }
                    cb.onFailure(new TimeoutException("Simulated response timeout"));
                    message = String.format("Response latency (%dms) exceeded timeout (%dms). Attempts=%d.",
                            artificialDelay, policy.getResponseTimeoutMs(), attempts);
                    recordResilienceEvent("TIMEOUT_OCCURRED", depId, failureClass, artificialDelay, message, actor);
                } else {
                    attempts = 1;
                    cb.onSuccess();
                    outcome = "SUCCESS";
                    message = String.format("Slow call completed within timeout budget (%dms <= %dms).",
                            artificialDelay, policy.getResponseTimeoutMs());
                }
                updateCircuitEntity(depId, cb.getState().name(), outcome.startsWith("SUCCESS"), false);
            }
            case "TIMEOUT" -> {
                failureClass = ResilienceFailureType.OVERALL_DEADLINE_EXCEEDED.name();
                attempts = isIdempotent && policy.getRetryEnabled() ? policy.getMaxAttempts() : 1; // INV-RES-03
                cb.onFailure(new TimeoutException("Overall operation deadline exceeded"));

                if (allowFallback) {
                    outcome = "DEGRADED_FALLBACK";
                    fallbackApplied = policy.getFallbackStrategy();
                    message = "Downstream timed out. Safe degraded fallback activated.";
                    recordResilienceEvent("FALLBACK_ACTIVATED", depId, failureClass, (long) policy.getOverallDeadlineMs(), message, actor);
                } else {
                    outcome = "TIMEOUT_EXCEEDED";
                    message = "Downstream timed out. Fast-fail error propagated.";
                    recordResilienceEvent("TIMEOUT_OCCURRED", depId, failureClass, (long) policy.getOverallDeadlineMs(), message, actor);
                }
                updateCircuitEntity(depId, cb.getState().name(), false, false);
            }
            case "5XX_ERROR" -> {
                failureClass = ResilienceFailureType.INTERNAL_SERVER_ERROR.name();
                attempts = isIdempotent && policy.getRetryEnabled() ? policy.getMaxAttempts() : 1; // INV-RES-03

                // Record failure into circuit breaker
                for (int i = 0; i < attempts; i++) {
                    cb.onFailure(new RuntimeException("Downstream HTTP 503 Service Unavailable"));
                }

                if (allowFallback) {
                    outcome = "DEGRADED_FALLBACK";
                    fallbackApplied = policy.getFallbackStrategy();
                    message = "Downstream 503 received. Fallback activated.";
                    recordResilienceEvent("FALLBACK_ACTIVATED", depId, failureClass, 45L, message, actor);
                } else {
                    outcome = "FAST_FAILED";
                    message = "Downstream 503 received. Failed fast with HTTP 503.";
                    recordResilienceEvent("RETRY_EXHAUSTED", depId, failureClass, 45L, message, actor);
                }
                updateCircuitEntity(depId, cb.getState().name(), false, false);
            }
            case "NON_IDEMPOTENT_MUTATION" -> {
                failureClass = ResilienceFailureType.NON_RETRYABLE_CLIENT_ERROR.name();
                attempts = 1; // INV-RES-03: Strictly single attempt!
                cb.onFailure(new RuntimeException("Non-idempotent mutation failure"));
                outcome = "FAST_FAILED";
                message = "Non-idempotent operation failed. Automatic retry strictly prevented.";
                recordResilienceEvent("RETRY_PREVENTED", depId, failureClass, 30L, message, actor);
                updateCircuitEntity(depId, cb.getState().name(), false, false);
            }
            default -> {
                attempts = 1;
                cb.onSuccess();
                outcome = "SUCCESS";
                message = "Default simulation completed.";
                updateCircuitEntity(depId, cb.getState().name(), true, false);
            }
        }

        long duration = System.currentTimeMillis() - start;

        return SimulateResilienceResponse.builder()
                .policyId(policyId)
                .dependencyId(depId)
                .scenario(scenario)
                .outcome(outcome)
                .executionDurationMs(duration)
                .attemptsExecuted(attempts)
                .circuitStateAfter(cb.getState().name())
                .fallbackApplied(fallbackApplied)
                .failureClassification(failureClass)
                .message(message)
                .correlationId(correlationId)
                .timestamp(OffsetDateTime.now())
                .build();
    }

    private void validatePolicyBoundaries(int connectTimeout, int responseTimeout, int overallDeadline, int maxAttempts) {
        if (connectTimeout <= 0 || connectTimeout > 10000) {
            throw new IllegalArgumentException("connectTimeoutMs must be between 1 and 10000 ms");
        }
        if (responseTimeout <= 0 || responseTimeout > 30000) {
            throw new IllegalArgumentException("responseTimeoutMs must be between 1 and 30000 ms");
        }
        if (overallDeadline <= responseTimeout) {
            throw new IllegalArgumentException("overallDeadlineMs must be greater than responseTimeoutMs");
        }
        if (maxAttempts < 1 || maxAttempts > 10) {
            throw new IllegalArgumentException("maxAttempts must be between 1 and 10");
        }
    }

    private void updateCircuitEntity(String depId, String state, boolean isSuccess, boolean isRejected) {
        try {
            Optional<SupportResilienceCircuitStateEntity> opt = circuitStateRepository.findByDependencyId(depId);
            SupportResilienceCircuitStateEntity entity = opt.orElseGet(() -> SupportResilienceCircuitStateEntity.builder()
                    .dependencyId(depId)
                    .totalCalls(0L)
                    .successfulCalls(0L)
                    .failedCalls(0L)
                    .rejectedCalls(0L)
                    .consecutiveFailures(0)
                    .build());

            entity.setState(state);
            entity.setTotalCalls(entity.getTotalCalls() + 1);
            if (isSuccess) {
                entity.setSuccessfulCalls(entity.getSuccessfulCalls() + 1);
                entity.setConsecutiveFailures(0);
                entity.setLastSuccessAt(OffsetDateTime.now());
            } else if (isRejected) {
                entity.setRejectedCalls(entity.getRejectedCalls() + 1);
            } else {
                entity.setFailedCalls(entity.getFailedCalls() + 1);
                entity.setConsecutiveFailures(entity.getConsecutiveFailures() + 1);
                entity.setLastFailureAt(OffsetDateTime.now());
            }
            circuitStateRepository.save(entity);
        } catch (Exception e) {
            log.trace("Error updating circuit state entity: {}", e.getMessage());
        }
    }

    private void recordResilienceEvent(String eventType, String depId, String failureType, Long durationMs, String details, String actor) {
        try {
            String eventId = "REV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            String correlationId = MDC.get("correlationId");
            if (correlationId == null) {
                correlationId = UUID.randomUUID().toString();
            }

            SupportResilienceEventEntity event = SupportResilienceEventEntity.builder()
                    .eventId(eventId)
                    .eventType(eventType)
                    .dependencyId(depId)
                    .failureType(failureType)
                    .durationMs(durationMs)
                    .details(details)
                    .correlationId(correlationId)
                    .actor(actor != null ? actor : "system")
                    .build();

            eventRepository.save(event);
        } catch (Exception e) {
            log.trace("Error saving resilience event: {}", e.getMessage());
        }
    }

    private CircuitBreakerStatusDto mapCircuitToDto(SupportResilienceCircuitStateEntity entity) {
        Bulkhead bh = bulkheads.computeIfAbsent(entity.getDependencyId().toLowerCase(), Bulkhead::new);
        long total = entity.getTotalCalls();
        double failureRate = total > 0 ? ((double) entity.getFailedCalls() / (double) total) * 100.0 : 0.0;

        return CircuitBreakerStatusDto.builder()
                .dependencyId(entity.getDependencyId())
                .state(entity.getState())
                .consecutiveFailures(entity.getConsecutiveFailures())
                .totalCalls(entity.getTotalCalls())
                .successfulCalls(entity.getSuccessfulCalls())
                .failedCalls(entity.getFailedCalls())
                .rejectedCalls(entity.getRejectedCalls())
                .failureRatePct(Math.round(failureRate * 10.0) / 10.0)
                .availableBulkheadPermits(bh.getAvailablePermits())
                .maxBulkheadPermits(bh.getMaxConcurrentCalls())
                .lastStateTransitionAt(entity.getLastStateTransitionAt())
                .lastFailureAt(entity.getLastFailureAt())
                .lastSuccessAt(entity.getLastSuccessAt())
                .overrideState(entity.getOverrideState())
                .overrideReason(entity.getOverrideReason())
                .build();
    }

    private ResiliencePolicyDto mapPolicyToDto(SupportResiliencePolicyEntity entity) {
        return ResiliencePolicyDto.builder()
                .policyId(entity.getPolicyId())
                .dependencyId(entity.getDependencyId())
                .operationCategory(entity.getOperationCategory())
                .connectTimeoutMs(entity.getConnectTimeoutMs())
                .responseTimeoutMs(entity.getResponseTimeoutMs())
                .overallDeadlineMs(entity.getOverallDeadlineMs())
                .retryEnabled(entity.getRetryEnabled())
                .maxAttempts(entity.getMaxAttempts())
                .initialBackoffMs(entity.getInitialBackoffMs())
                .maxBackoffMs(entity.getMaxBackoffMs())
                .circuitBreakerEnabled(entity.getCircuitBreakerEnabled())
                .failureRateThreshold(entity.getFailureRateThreshold())
                .slowCallThresholdMs(entity.getSlowCallThresholdMs())
                .openDurationSeconds(entity.getOpenDurationSeconds())
                .halfOpenPermits(entity.getHalfOpenPermits())
                .bulkheadMaxConcurrent(entity.getBulkheadMaxConcurrent())
                .fallbackStrategy(entity.getFallbackStrategy())
                .enabled(entity.getEnabled())
                .description(entity.getDescription())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ResilienceEventDto mapEventToDto(SupportResilienceEventEntity entity) {
        return ResilienceEventDto.builder()
                .eventId(entity.getEventId())
                .eventType(entity.getEventType())
                .dependencyId(entity.getDependencyId())
                .failureType(entity.getFailureType())
                .durationMs(entity.getDurationMs())
                .details(entity.getDetails())
                .correlationId(entity.getCorrelationId())
                .actor(entity.getActor())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private ResilienceCatalogDto buildFallbackCatalog() {
        return ResilienceCatalogDto.builder()
                .module("108")
                .phase("22")
                .title("Resilience Patterns, Timeouts, Circuit Breakers & Failure Isolation")
                .version("1.0.0")
                .domains(List.of(
                        Map.of("domainKey", "TIMEOUT_GOVERNANCE", "name", "Bounded Timeout Governance & Deadline Budgets"),
                        Map.of("domainKey", "CIRCUIT_BREAKER_ORCHESTRATION", "name", "Circuit Breaker State Machine & Lifecycle Management"),
                        Map.of("domainKey", "BOUNDED_RETRY_ENGINE", "name", "Bounded Retry Engine & Thundering Herd Prevention"),
                        Map.of("domainKey", "BULKHEAD_FAILURE_ISOLATION", "name", "Bulkhead Concurrency & Resource Isolation"),
                        Map.of("domainKey", "CONTROLLED_FALLBACKS", "name", "Controlled Fallbacks & Graceful Degradation"),
                        Map.of("domainKey", "FAILURE_CLASSIFICATION", "name", "Unified Failure Classification & Diagnostics"),
                        Map.of("domainKey", "RESILIENCE_OPERATIONS_CONSOLE", "name", "SRE Resilience Operations & Policy Governance")
                ))
                .invariants(List.of(
                        Map.of("id", "INV-RES-01", "name", "Bounded Outbound Timeouts & Deadline Budgets"),
                        Map.of("id", "INV-RES-02", "name", "Deterministic Circuit State Progression"),
                        Map.of("id", "INV-RES-03", "name", "Non-Idempotent Operation Retry Prevention"),
                        Map.of("id", "INV-RES-04", "name", "Safe Degradation & Non-Fabricated Results"),
                        Map.of("id", "INV-RES-05", "name", "Bulkhead Concurrency Saturation Protection"),
                        Map.of("id", "INV-RES-06", "name", "Low-Cardinality Resilience Telemetry"),
                        Map.of("id", "INV-RES-07", "name", "Auditor Zero-Mutation Guard"),
                        Map.of("id", "INV-RES-08", "name", "Resilience Lifecycle Audit Trail")
                ))
                .build();
    }
}


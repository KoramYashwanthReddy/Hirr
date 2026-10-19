package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.modules.calendar.dto.ProviderCircuitBreakerStateDto;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.metrics.CalendarOperationalMetrics;
import com.hyrrapp.modules.calendar.service.CalendarDegradationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarDegradationServiceImpl implements CalendarDegradationService {

    private final CalendarOperationalMetrics metrics;

    private static final int FAILURE_THRESHOLD = 5;
    private static final Duration CIRCUIT_OPEN_COOLDOWN = Duration.ofSeconds(60);

    private static class CircuitState {
        final AtomicInteger consecutiveFailures = new AtomicInteger(0);
        final AtomicLong totalRequests = new AtomicLong(0);
        final AtomicLong totalFailures = new AtomicLong(0);
        volatile LocalDateTime lastFailureTime;
        volatile LocalDateTime lastSuccessTime;
        volatile String lastErrorMessage;
        volatile boolean circuitOpen = false;
    }

    private final Map<CalendarProvider, CircuitState> providerStates = new ConcurrentHashMap<>();

    private CircuitState getState(CalendarProvider provider) {
        return providerStates.computeIfAbsent(provider, p -> new CircuitState());
    }

    @Override
    public boolean canExecuteExternalCall(CalendarProvider provider) {
        if (provider == null) {
            return true;
        }
        CircuitState state = getState(provider);
        if (!state.circuitOpen) {
            return true;
        }

        // Half-open probe if cooldown elapsed
        if (state.lastFailureTime != null &&
                Duration.between(state.lastFailureTime, LocalDateTime.now()).compareTo(CIRCUIT_OPEN_COOLDOWN) > 0) {
            log.info("Circuit breaker for provider {} entering HALF-OPEN probe state", provider);
            return true;
        }

        log.warn("Circuit breaker for provider {} is OPEN. Fast-failing outbound request to protect application resources.", provider);
        return false;
    }

    @Override
    public void recordSuccess(CalendarProvider provider) {
        if (provider == null) return;
        CircuitState state = getState(provider);
        state.totalRequests.incrementAndGet();
        state.consecutiveFailures.set(0);
        state.lastSuccessTime = LocalDateTime.now();
        if (state.circuitOpen) {
            log.info("Circuit breaker for provider {} transitioned to CLOSED (Healthy)", provider);
            state.circuitOpen = false;
            updateGlobalCircuitGauge();
        }
    }

    @Override
    public void recordFailure(CalendarProvider provider, String errorMessage) {
        if (provider == null) return;
        CircuitState state = getState(provider);
        state.totalRequests.incrementAndGet();
        state.totalFailures.incrementAndGet();
        int failures = state.consecutiveFailures.incrementAndGet();
        state.lastFailureTime = LocalDateTime.now();
        state.lastErrorMessage = errorMessage;

        if (failures >= FAILURE_THRESHOLD && !state.circuitOpen) {
            state.circuitOpen = true;
            log.error("Circuit breaker for provider {} TRIPPED to OPEN after {} consecutive failures. Error: {}",
                    provider, failures, errorMessage);
            updateGlobalCircuitGauge();
        }
    }

    @Override
    public void resetCircuitBreaker(CalendarProvider provider) {
        if (provider == null) return;
        CircuitState state = getState(provider);
        state.consecutiveFailures.set(0);
        state.circuitOpen = false;
        state.lastErrorMessage = null;
        log.info("Circuit breaker for provider {} was manually RESET by operator", provider);
        updateGlobalCircuitGauge();
    }

    @Override
    public Map<CalendarProvider, ProviderCircuitBreakerStateDto> getCircuitBreakerStatuses() {
        Map<CalendarProvider, ProviderCircuitBreakerStateDto> result = new EnumMap<>(CalendarProvider.class);
        for (CalendarProvider p : CalendarProvider.values()) {
            CircuitState s = getState(p);
            long total = s.totalRequests.get();
            long fails = s.totalFailures.get();
            double failRate = total > 0 ? ((double) fails / total) * 100.0 : 0.0;

            String stateLabel;
            if (s.circuitOpen) {
                stateLabel = "CIRCUIT_OPEN";
            } else if (s.consecutiveFailures.get() > 0) {
                stateLabel = "DEGRADED";
            } else {
                stateLabel = "HEALTHY";
            }

            result.put(p, ProviderCircuitBreakerStateDto.builder()
                    .provider(p)
                    .state(stateLabel)
                    .consecutiveFailures(s.consecutiveFailures.get())
                    .totalRequests(total)
                    .totalFailures(fails)
                    .failureRatePercentage(Math.round(failRate * 10.0) / 10.0)
                    .lastFailureTime(s.lastFailureTime)
                    .lastSuccessTime(s.lastSuccessTime)
                    .lastErrorMessage(s.lastErrorMessage)
                    .executionAllowed(!s.circuitOpen)
                    .build());
        }
        return result;
    }

    private void updateGlobalCircuitGauge() {
        boolean anyOpen = providerStates.values().stream().anyMatch(s -> s.circuitOpen);
        metrics.setCircuitBreakerState(anyOpen);
    }
}

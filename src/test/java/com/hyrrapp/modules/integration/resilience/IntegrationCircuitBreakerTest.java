package com.hyrrapp.modules.integration.resilience;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("IntegrationCircuitBreaker Lifecycle & State Transition Tests")
class IntegrationCircuitBreakerTest {

    private IntegrationCircuitBreaker circuitBreaker;
    private CircuitBreakerConfig config;

    @BeforeEach
    void setUp() {
        config = CircuitBreakerConfig.builder()
                .failureThreshold(3)
                .openDuration(Duration.ofMillis(300)) // Short duration for fast testing
                .halfOpenPermits(2)
                .build();
        circuitBreaker = new IntegrationCircuitBreaker("test-provider", config);
    }

    @Test
    @DisplayName("Starts in CLOSED state")
    void startsClosed() {
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
        CircuitBreakerMetricsDto metrics = circuitBreaker.getMetrics();
        assertEquals(0, metrics.getConsecutiveFailures());
        assertEquals(0, metrics.getTotalCalls());
    }

    @Test
    @DisplayName("Transitions from CLOSED to OPEN after failureThreshold consecutive failures")
    void transitionsToOpenOnThreshold() {
        // 2 failures: still CLOSED
        circuitBreaker.onFailure(new RuntimeException("Error 1"));
        circuitBreaker.onFailure(new RuntimeException("Error 2"));
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());

        // 3rd failure: trips to OPEN
        circuitBreaker.onFailure(new RuntimeException("Error 3"));
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());

        // Further calls should fast-fail with CircuitBreakerOpenException
        CircuitBreakerOpenException ex = assertThrows(CircuitBreakerOpenException.class, () ->
                circuitBreaker.acquirePermission());
        assertEquals("test-provider", ex.getCircuitKey());
    }

    @Test
    @DisplayName("Transitions from OPEN to HALF_OPEN after openDuration expires")
    void transitionsToHalfOpenAfterTimeout() throws InterruptedException {
        // Trip circuit to OPEN
        for (int i = 0; i < 3; i++) {
            circuitBreaker.onFailure(new RuntimeException("Failure " + i));
        }
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());

        // Wait for openDuration (300ms) to expire
        Thread.sleep(350);

        // Next check should automatically transition state to HALF_OPEN
        assertEquals(CircuitState.HALF_OPEN, circuitBreaker.getState());
    }

    @Test
    @DisplayName("Transitions from HALF_OPEN to CLOSED if all trial permits succeed")
    void transitionsFromHalfOpenToClosedOnSuccess() throws InterruptedException {
        // Trip to OPEN
        for (int i = 0; i < 3; i++) {
            circuitBreaker.onFailure(new RuntimeException("Fail"));
        }
        Thread.sleep(350);
        assertEquals(CircuitState.HALF_OPEN, circuitBreaker.getState());

        // Permit 1 succeeds
        circuitBreaker.acquirePermission();
        circuitBreaker.onSuccess();
        assertEquals(CircuitState.HALF_OPEN, circuitBreaker.getState());

        // Permit 2 succeeds (halfOpenPermits = 2) -> returns to CLOSED
        circuitBreaker.acquirePermission();
        circuitBreaker.onSuccess();
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
    }

    @Test
    @DisplayName("Transitions from HALF_OPEN back to OPEN if any trial permit fails")
    void transitionsFromHalfOpenToOpenOnTrialFailure() throws InterruptedException {
        // Trip to OPEN
        for (int i = 0; i < 3; i++) {
            circuitBreaker.onFailure(new RuntimeException("Fail"));
        }
        Thread.sleep(350);
        assertEquals(CircuitState.HALF_OPEN, circuitBreaker.getState());

        // First trial permit fails -> immediately trips back to OPEN
        circuitBreaker.acquirePermission();
        circuitBreaker.onFailure(new RuntimeException("Probe failed"));
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());
    }

    @Test
    @DisplayName("Manual reset restores CLOSED state immediately")
    void manualResetRestoresClosed() {
        circuitBreaker.trip();
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());

        circuitBreaker.reset();
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
        assertEquals(0, circuitBreaker.getMetrics().getConsecutiveFailures());
    }

    @Test
    @DisplayName("Thread-safety under concurrent load")
    void threadSafetyUnderConcurrentLoad() throws InterruptedException {
        int threadCount = 20;
        int operationsPerThread = 50;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        AtomicInteger successCounter = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < operationsPerThread; j++) {
                        try {
                            circuitBreaker.acquirePermission();
                            circuitBreaker.onSuccess();
                            successCounter.incrementAndGet();
                        } catch (CircuitBreakerOpenException ignored) {
                        }
                    }
                } catch (InterruptedException ignored) {
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        endLatch.await();
        executor.shutdown();

        assertEquals(threadCount * operationsPerThread, circuitBreaker.getMetrics().getSuccessfulCalls());
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
    }
}

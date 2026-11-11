package com.hyrrapp.modules.billing.security.abuse;

import com.hyrrapp.common.communication.resilience.CircuitBreaker;
import com.hyrrapp.common.communication.resilience.CircuitBreakerConfig;
import com.hyrrapp.common.communication.resilience.CircuitBreakerOpenException;
import com.hyrrapp.common.communication.resilience.CircuitBreakerRegistry;
import com.hyrrapp.common.communication.resilience.CircuitState;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.payment.PaymentErrorCategory;
import com.hyrrapp.modules.billing.payment.PaymentProviderException;
import com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Enterprise Circuit Breaker & Retry-Storm Defense for Payment Gateway integrations (Module 19).
 * Prevents cascading thread exhaustion, repeated timeouts, and duplicate debit storms.
 */
@Service
@Slf4j
public class RazorpayCircuitBreakerService {

    public static final String SERVICE_NAME = "razorpay";
    private final CircuitBreaker circuitBreaker;
    private final BillingSecurityIncidentService incidentService;
    private final Random random = new Random();

    @Autowired
    public RazorpayCircuitBreakerService(
            @Autowired(required = false) CircuitBreakerRegistry registry,
            @Autowired(required = false) BillingSecurityIncidentService incidentService
    ) {
        this.incidentService = incidentService;
        CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                .failureThreshold(5)
                .openDuration(Duration.ofSeconds(30))
                .halfOpenPermits(3)
                .recordFailurePredicate(throwable -> {
                    if (throwable instanceof PaymentProviderException ppe) {
                        return ppe.isTransientError();
                    }
                    if (throwable instanceof CircuitBreakerOpenException || throwable instanceof com.hyrrapp.common.communication.resilience.BulkheadFullException) {
                        return false;
                    }
                    if (throwable.getCause() instanceof PaymentProviderException ppeCause) {
                        return ppeCause.isTransientError();
                    }
                    if (throwable instanceof java.io.IOException || throwable instanceof java.util.concurrent.TimeoutException) {
                        return true;
                    }
                    return true;
                })
                .build();

        if (registry != null) {
            this.circuitBreaker = registry.getOrCreate(SERVICE_NAME, config);
        } else {
            this.circuitBreaker = new CircuitBreaker(SERVICE_NAME, config);
        }

        this.circuitBreaker.addStateTransitionListener((oldState, newState) -> {
            log.warn("Razorpay CircuitBreaker transitioned: {} -> {}", oldState, newState);
            if (newState == CircuitState.OPEN && this.incidentService != null) {
                try {
                    this.incidentService.recordIncident(BillingSecurityIncidentDto.builder()
                            .incidentType(BillingIncidentType.CIRCUIT_BREAKER_TRIPPED.name())
                            .severity(BillingIncidentSeverity.HIGH.name())
                            .endpoint("https://api.razorpay.com")
                            .summary("Razorpay payment gateway circuit breaker tripped to OPEN due to 5+ consecutive failures")
                            .detailsJson("{\"state\":\"OPEN\",\"openDurationSeconds\":30}")
                            .build());
                } catch (Exception ex) {
                    log.warn("Failed recording circuit breaker incident: {}", ex.getMessage());
                }
            }
        });
    }

    /**
     * Executes a payment provider call protected by the circuit breaker and bounded backoff.
     */
    public <T> T execute(Supplier<T> providerCall, String operationName) {
        int maxAttempts = 3;
        long initialDelayMs = 200;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return circuitBreaker.execute(providerCall);
            } catch (CircuitBreakerOpenException ex) {
                log.error("Razorpay circuit breaker is OPEN. Fast-failing operation '{}'.", operationName);
                throw new PaymentProviderException(
                        PaymentProviderType.RAZORPAY,
                        PaymentErrorCategory.PROVIDER_UNAVAILABLE,
                        "Payment provider temporarily unavailable (Circuit Breaker OPEN). Please retry shortly."
                );
            } catch (PaymentProviderException ppe) {
                if (!isRetryable(ppe) || attempt == maxAttempts) {
                    throw ppe;
                }
                long jitter = random.nextInt(100);
                long sleepMs = initialDelayMs * (1L << (attempt - 1)) + jitter;
                log.warn("Retryable error on Razorpay '{}' (attempt {}/{}). Retrying in {}ms: {}",
                        operationName, attempt, maxAttempts, sleepMs, ppe.getMessage());
                try {
                    Thread.sleep(sleepMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw ppe;
                }
            } catch (Exception ex) {
                // Non-PaymentProviderException or unknown runtime exception
                throw ex;
            }
        }

        throw new PaymentProviderException(
                PaymentProviderType.RAZORPAY,
                PaymentErrorCategory.PROVIDER_UNAVAILABLE,
                "Payment provider operation failed after max retry attempts"
        );
    }

    public boolean isRetryable(PaymentProviderException ex) {
        if (ex == null) {
            return false;
        }
        return ex.isTransientError();
    }

    public CircuitState getState() {
        return circuitBreaker.getState();
    }

    public void reset() {
        circuitBreaker.reset();
    }

    public CircuitBreaker getCircuitBreaker() {
        return circuitBreaker;
    }

    @jakarta.annotation.PostConstruct
    public void init() {
        this.circuitBreaker.reset();
        log.info("RazorpayCircuitBreakerService initialized with fresh CLOSED state.");
    }
}


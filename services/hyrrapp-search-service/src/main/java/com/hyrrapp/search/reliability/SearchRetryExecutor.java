package com.hyrrapp.search.reliability;

import com.hyrrapp.search.api.SearchExecutionUnavailableException;
import com.hyrrapp.search.observability.SearchOperationMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * Robust retry executor for idempotent HUSP search operations (Module 48).
 * Enforces failure classification, exponential backoff, randomized jitter,
 * and overall deadline ceilings to prevent retry storms.
 */
@Slf4j
@Component
public class SearchRetryExecutor {

    private final SearchFailureClassifier failureClassifier;
    private final SearchResilienceProperties resilienceProperties;
    private final ObjectProvider<SearchOperationMetrics> metricsProvider;

    @org.springframework.beans.factory.annotation.Autowired
    public SearchRetryExecutor(
            SearchFailureClassifier failureClassifier,
            SearchResilienceProperties resilienceProperties,
            ObjectProvider<SearchOperationMetrics> metricsProvider) {
        this.failureClassifier = failureClassifier != null ? failureClassifier : new SearchFailureClassifier();
        this.resilienceProperties = resilienceProperties != null ? resilienceProperties : new SearchResilienceProperties();
        this.metricsProvider = metricsProvider;
    }

    public SearchRetryExecutor(
            SearchFailureClassifier failureClassifier,
            SearchResilienceProperties resilienceProperties) {
        this(failureClassifier, resilienceProperties, null);
    }

    @FunctionalInterface
    public interface RetryableTask<T, E extends Throwable> {
        T run() throws E;
    }

    /**
     * Executes a supplier task with bounded retries and exponential backoff.
     *
     * @param operationName logical operation name for logging and telemetry
     * @param task supplier yielding result
     * @param <T> result type
     * @return operation result
     */
    public <T> T execute(String operationName, Supplier<T> task) {
        return execute(operationName, null, task);
    }

    /**
     * Executes a supplier task with custom bounded retry policy.
     *
     * @param operationName logical operation name for logging and telemetry
     * @param customPolicy explicit policy override, or null to use configuration
     * @param task supplier yielding result
     * @param <T> result type
     * @return operation result
     */
    public <T> T execute(String operationName, BoundedRetryPolicy customPolicy, Supplier<T> task) {
        return executeWithException(operationName, customPolicy, task::get);
    }

    /**
     * Executes an operation that may throw a checked exception with bounded retries.
     *
     * @param operationName logical operation name
     * @param task task yielding result or throwing checked exception
     * @param <T> result type
     * @param <E> exception type
     * @return operation result
     * @throws E if retries are exhausted or exception is non-retryable
     */
    public <T, E extends Throwable> T executeWithException(String operationName, RetryableTask<T, E> task) throws E {
        return executeWithException(operationName, null, task);
    }

    /**
     * Executes an operation that may throw a checked exception with custom bounded retry policy.
     *
     * @param operationName logical operation name
     * @param customPolicy explicit policy override, or null to use configuration
     * @param task task yielding result or throwing checked exception
     * @param <T> result type
     * @param <E> exception type
     * @return operation result
     * @throws E if retries are exhausted or exception is non-retryable
     */
    @SuppressWarnings("unchecked")
    public <T, E extends Throwable> T executeWithException(
            String operationName,
            BoundedRetryPolicy customPolicy,
            RetryableTask<T, E> task) throws E {

        BoundedRetryPolicy policy = customPolicy != null
                ? customPolicy
                : resilienceProperties.getRetry().toPolicy();

        if (!resilienceProperties.getRetry().isEnabled()) {
            return task.run();
        }

        long startNanos = System.nanoTime();
        int attempt = 1;

        while (true) {
            try {
                T result = task.run();
                if (attempt > 1) {
                    log.info("Operation '{}' succeeded after retry attempt {} (elapsed: {}ms)",
                            operationName, attempt, elapsedMs(startNanos));
                    recordRetryMetric(operationName, attempt, true);
                }
                return result;
            } catch (Throwable t) {
                // 1. Strict non-retryable check: client validation, auth, and poison-pills must never be retried
                if (!failureClassifier.isRetryable(t)) {
                    log.debug("Operation '{}' failed with non-retryable error {}: {}",
                            operationName, t.getClass().getSimpleName(), t.getMessage());
                    sneakyThrow(t);
                }

                long elapsedMs = elapsedMs(startNanos);

                // 2. Bound check: max attempts or cumulative budget reached
                if (!policy.canRetry(attempt, elapsedMs)) {
                    log.warn("Operation '{}' exhausted retries (attempt: {}/{}, elapsed: {}ms/budget: {}ms): {}",
                            operationName, attempt, policy.getMaxAttempts(), elapsedMs, policy.getTotalBudgetMs(), t.getMessage());
                    recordRetryMetric(operationName, attempt, false);
                    recordExhaustedMetric(operationName);
                    sneakyThrow(t);
                }

                // 3. Calculate jittered backoff delay
                long delayMs = policy.calculateBackoffMs(attempt);
                log.info("Operation '{}' transient failure on attempt {}/{}. Retrying in {}ms (elapsed: {}ms): {}",
                        operationName, attempt, policy.getMaxAttempts(), delayMs, elapsedMs, t.getMessage());
                recordRetryMetric(operationName, attempt, false);

                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new SearchExecutionUnavailableException("Operation '" + operationName + "' interrupted during retry backoff");
                }

                attempt++;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable> void sneakyThrow(Throwable t) throws E {
        throw (E) t;
    }

    private long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private void recordRetryMetric(String op, int attempt, boolean success) {
        if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
            try {
                metricsProvider.getIfAvailable().recordRetry(op, attempt, success);
            } catch (Exception ex) {
                log.debug("Metric recording suppressed error: {}", ex.getMessage());
            }
        }
    }

    private void recordExhaustedMetric(String op) {
        if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
            try {
                metricsProvider.getIfAvailable().recordError("retry_exhausted", op);
            } catch (Exception ex) {
                log.debug("Metric recording suppressed error: {}", ex.getMessage());
            }
        }
    }
}

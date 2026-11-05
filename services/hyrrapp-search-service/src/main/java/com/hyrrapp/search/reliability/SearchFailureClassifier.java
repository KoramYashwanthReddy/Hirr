package com.hyrrapp.search.reliability;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.search.api.SearchExecutionUnavailableException;
import com.hyrrapp.search.api.SearchRequestValidationException;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.sql.SQLException;
import java.sql.SQLTransientException;
import java.util.Locale;

/**
 * Standardized failure classification engine for HUSP search operations (Module 48).
 * Inspects exception types and causal chains to determine transient vs permanent fault semantics.
 */
@Component
public class SearchFailureClassifier {

    /**
     * Classifies a throwable into its standardized {@link SearchFailureCategory}.
     *
     * @param throwable exception to classify
     * @return standardized failure category
     */
    public SearchFailureCategory classify(Throwable throwable) {
        if (throwable == null) {
            return SearchFailureCategory.UNMAPPED_FAILURE;
        }

        // 1. Direct type checks for domain and security exceptions
        if (throwable instanceof CircuitBreakerOpenException) {
            return SearchFailureCategory.CIRCUIT_BREAKER_OPEN;
        }
        if (throwable instanceof BulkheadCapacityExceededException) {
            return SearchFailureCategory.BULKHEAD_CAPACITY_EXCEEDED;
        }
        if (throwable instanceof AccessDeniedException) {
            return SearchFailureCategory.PERMANENT_AUTHORIZATION_DENIED;
        }
        if (throwable instanceof SearchRequestValidationException
                || throwable instanceof MethodArgumentNotValidException
                || throwable instanceof BadRequestException
                || throwable instanceof HttpMessageNotReadableException
                || throwable instanceof IllegalArgumentException) {
            return SearchFailureCategory.PERMANENT_VALIDATION_ERROR;
        }
        if (throwable instanceof ResourceNotFoundException) {
            return SearchFailureCategory.PERMANENT_RESOURCE_NOT_FOUND;
        }

        // 2. OpenSearch specific status checks
        if (throwable instanceof OpenSearchException osEx) {
            int status = osEx.status();
            if (status == 400) {
                return SearchFailureCategory.PERMANENT_VALIDATION_ERROR;
            }
            if (status == 401 || status == 403) {
                return SearchFailureCategory.PERMANENT_AUTHORIZATION_DENIED;
            }
            if (status == 404) {
                return SearchFailureCategory.PERMANENT_RESOURCE_NOT_FOUND;
            }
            if (status == 429 || status == 503) {
                return SearchFailureCategory.TRANSIENT_RESOURCE_BUSY;
            }
            if (status == 504 || status == 408) {
                return SearchFailureCategory.TRANSIENT_NETWORK_TIMEOUT;
            }
        }

        // 3. Inspect causal chain for transient network/socket/database failures
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SocketTimeoutException) {
                return SearchFailureCategory.TRANSIENT_NETWORK_TIMEOUT;
            }
            if (current instanceof ConnectException) {
                return SearchFailureCategory.TRANSIENT_CONNECTION_REFUSED;
            }
            if (current instanceof SQLTransientException) {
                return SearchFailureCategory.TRANSIENT_RESOURCE_BUSY;
            }
            if (current instanceof SQLException sqlEx) {
                String sqlState = sqlEx.getSQLState();
                if (sqlState != null && (sqlState.startsWith("08") || sqlState.startsWith("57P"))) {
                    return SearchFailureCategory.TRANSIENT_CONNECTION_REFUSED;
                }
            }
            if (current instanceof IOException) {
                String msg = current.getMessage() != null ? current.getMessage().toLowerCase(Locale.ROOT) : "";
                if (msg.contains("timeout") || msg.contains("timed out")) {
                    return SearchFailureCategory.TRANSIENT_NETWORK_TIMEOUT;
                }
                if (msg.contains("connection refused") || msg.contains("reset by peer")) {
                    return SearchFailureCategory.TRANSIENT_CONNECTION_REFUSED;
                }
            }

            // Inspect SearchExecutionUnavailableException messages
            if (current instanceof SearchExecutionUnavailableException) {
                String msg = current.getMessage() != null ? current.getMessage().toLowerCase(Locale.ROOT) : "";
                if (msg.contains("timed out") || msg.contains("timeout")) {
                    return SearchFailureCategory.TRANSIENT_NETWORK_TIMEOUT;
                }
                if (msg.contains("circuit breaker") && msg.contains("open")) {
                    return SearchFailureCategory.CIRCUIT_BREAKER_OPEN;
                }
                if (msg.contains("bulkhead") || msg.contains("capacity limit")) {
                    return SearchFailureCategory.BULKHEAD_CAPACITY_EXCEEDED;
                }
            }

            current = current.getCause();
        }

        // Fallback for general unclassified exceptions
        return SearchFailureCategory.UNMAPPED_FAILURE;
    }

    /**
     * Determines whether an error is transient and safe to retry for idempotent operations.
     */
    public boolean isRetryable(Throwable throwable) {
        return classify(throwable).isRetryable();
    }

    /**
     * Determines whether an error is a permanent client/business failure that must never be retried.
     */
    public boolean isPermanent(Throwable throwable) {
        return classify(throwable).isPermanent();
    }
}


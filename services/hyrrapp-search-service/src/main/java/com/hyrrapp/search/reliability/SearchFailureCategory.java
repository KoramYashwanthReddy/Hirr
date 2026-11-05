package com.hyrrapp.search.reliability;

import lombok.Getter;

/**
 * Standardized failure categories for HUSP search reliability and fault isolation (Module 48).
 * Distinguishes transient, retryable infrastructure anomalies from permanent, non-retryable
 * client, validation, authorization, or poison-pill events.
 */
@Getter
public enum SearchFailureCategory {

    /**
     * Transient network read/socket timeout (e.g. OpenSearch query timed out, Redis read timeout).
     * Safe to retry for idempotent read queries within remaining orchestration deadline.
     */
    TRANSIENT_NETWORK_TIMEOUT(true, false, 503, "timeout"),

    /**
     * Transient transport connection refusal or reset (e.g. engine node restart, socket reset).
     * Safe to retry with exponential backoff and jitter.
     */
    TRANSIENT_CONNECTION_REFUSED(true, false, 503, "connection_refused"),

    /**
     * Transient resource saturation, thread pool rejection, or 429 Too Many Requests from engine.
     * Safe to retry with decorrelated jitter.
     */
    TRANSIENT_RESOURCE_BUSY(true, false, 503, "dependency_unavailable"),

    /**
     * Permanent client request validation failure (e.g. invalid query syntax, out-of-range pagination).
     * NEVER retryable. Must return HTTP 400.
     */
    PERMANENT_VALIDATION_ERROR(false, true, 400, "invalid_request"),

    /**
     * Permanent authorization denial or tenant boundary violation.
     * NEVER retryable. Must return HTTP 403.
     */
    PERMANENT_AUTHORIZATION_DENIED(false, true, 403, "authorization_denied"),

    /**
     * Permanent unauthenticated caller.
     * NEVER retryable. Must return HTTP 401.
     */
    PERMANENT_AUTHENTICATION_REQUIRED(false, true, 401, "authorization_denied"),

    /**
     * Permanent resource not found.
     * NEVER retryable. Must return HTTP 404.
     */
    PERMANENT_RESOURCE_NOT_FOUND(false, true, 404, "invalid_request"),

    /**
     * Permanent payload corruption, poison-pill event, or schema incompatibility.
     * NEVER retryable. Must quarantine to Dead-Letter Topic (DLT).
     */
    PERMANENT_DATA_CORRUPTION(false, true, 400, "indexing_error"),

    /**
     * Downstream dependency circuit breaker is OPEN; requests fast-failed.
     * Non-retryable in current call context. Returns HTTP 503 or degrades to fallback.
     */
    CIRCUIT_BREAKER_OPEN(false, false, 503, "circuit_open"),

    /**
     * Concurrency bulkhead capacity exceeded; requests rejected to protect service stability.
     * Non-retryable in current call context. Returns HTTP 503.
     */
    BULKHEAD_CAPACITY_EXCEEDED(false, false, 503, "bulkhead_rejected"),

    /**
     * Unclassified or unmapped internal system exception.
     * Non-retryable by default. Returns HTTP 500.
     */
    UNMAPPED_FAILURE(false, false, 500, "internal_error");

    private final boolean retryable;
    private final boolean permanent;
    private final int httpStatus;
    private final String metricsCategory;

    SearchFailureCategory(boolean retryable, boolean permanent, int httpStatus, String metricsCategory) {
        this.retryable = retryable;
        this.permanent = permanent;
        this.httpStatus = httpStatus;
        this.metricsCategory = metricsCategory;
    }
}


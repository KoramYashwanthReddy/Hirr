package com.hyrrapp.common.communication;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise configuration properties for internal service communication,
 * discovery endpoints, and service-to-service authentication.
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.services")
public class InternalServiceProperties {

    /**
     * Canonical identifier of this local service instance (e.g. "hirrapp-monolith").
     */
    private String localServiceName = "hirrapp-monolith";

    /**
     * Shared secret key for authenticating internal service-to-service requests.
     */
    private String internalServiceKey = "";

    /**
     * Default connection timeout in milliseconds for cross-service calls.
     */
    private int defaultConnectTimeoutMs = 3000;

    /**
     * Default read/response timeout in milliseconds for cross-service calls.
     */
    private int defaultReadTimeoutMs = 5000;

    /**
     * Named target service endpoint configurations (e.g., "auth", "company", "jobs", "billing").
     */
    private Map<String, ServiceEndpointConfig> endpoints = new HashMap<>();

    /**
     * Set of authorized internal caller service identifiers.
     * Inbound requests with caller identities outside this allowlist are rejected.
     */
    private java.util.Set<String> allowedCallerServices = new java.util.HashSet<>(java.util.Set.of(
            "hirrapp-monolith",
            "hirrapp-core",
            "hyrrapp-core",
            "hirrapp-gateway",
            "hyrrapp-gateway",
            "hyrrapp-billing-service",
            "hirrapp-billing-service",
            "hirrapp-billing",
            "hyrrapp-billing",
            "hyrrapp-notification-service",
            "hirrapp-notification-service",
            "hirrapp-notification",
            "hyrrapp-notification",
            "hirrapp-worker",
            "hyrrapp-worker",
            "hirrapp-jobs",
            "hyrrapp-jobs",
            "hirrapp-interview",
            "hyrrapp-interview",
            "hirrapp-company",
            "hyrrapp-company",
            "hirrapp-candidate",
            "hyrrapp-candidate",
            "hirrapp-auth",
            "hyrrapp-auth",
            "hirrapp-identity",
            "hyrrapp-identity",
            "hirrapp-identity-service",
            "hyrrapp-identity-service",
            "hirrapp-profile",
            "hyrrapp-profile",
            "hirrapp-profile-service",
            "hyrrapp-profile-service",
            "calendar-sync-service",
            "calendar-service",
            "recruitment-worker"
    ));

    /**
     * Whether to strictly enforce the allowedCallerServices allowlist.
     */
    private boolean enforceCallerAllowlist = true;

    /**
     * Verifies if the given caller service identity is authorized.
     */
    public boolean isCallerAllowed(String callerService) {
        if (!enforceCallerAllowlist) {
            return callerService != null && !callerService.isBlank() && !"unknown-service".equalsIgnoreCase(callerService);
        }
        if (callerService == null || callerService.isBlank() || "unknown-service".equalsIgnoreCase(callerService)) {
            return false;
        }
        return allowedCallerServices.contains(callerService.trim().toLowerCase());
    }

    // --- Module 06 Resilience Settings ---

    /**
     * Maximum retry attempts for eligible idempotent requests.
     */
    private int retryMaxAttempts = 3;

    /**
     * Initial backoff duration in milliseconds for retries.
     */
    private long retryInitialBackoffMs = 100;

    /**
     * Maximum backoff duration in milliseconds for retries.
     */
    private long retryMaxBackoffMs = 1000;

    /**
     * Backoff multiplier for exponential backoff calculation.
     */
    private double retryBackoffMultiplier = 2.0;

    /**
     * Number of consecutive failures before tripping circuit breaker to OPEN.
     */
    private int circuitBreakerFailureThreshold = 5;

    /**
     * Duration in seconds the circuit breaker remains OPEN before transitioning to HALF_OPEN.
     */
    private int circuitBreakerOpenDurationSeconds = 10;

    /**
     * Number of trial permits allowed in HALF_OPEN state.
     */
    private int circuitBreakerHalfOpenPermits = 3;

    /**
     * Threshold in seconds after which a call is considered slow.
     */
    private int circuitBreakerSlowCallThresholdSeconds = 3;

    /**
     * Maximum concurrent internal calls permitted per downstream service by bulkhead.
     */
    private int bulkheadMaxConcurrentCalls = 25;

    /**
     * Maximum duration in milliseconds to wait for a bulkhead execution permit.
     */
    private long bulkheadMaxWaitDurationMs = 250;

    @jakarta.annotation.PostConstruct
    public void validateConfiguration() {
        if (defaultConnectTimeoutMs <= 0) {
            throw new IllegalStateException("defaultConnectTimeoutMs must be positive, was: " + defaultConnectTimeoutMs);
        }
        if (defaultReadTimeoutMs <= 0) {
            throw new IllegalStateException("defaultReadTimeoutMs must be positive, was: " + defaultReadTimeoutMs);
        }
        if (retryMaxAttempts < 1) {
            throw new IllegalStateException("retryMaxAttempts must be >= 1, was: " + retryMaxAttempts);
        }
        if (circuitBreakerFailureThreshold < 1) {
            throw new IllegalStateException("circuitBreakerFailureThreshold must be >= 1, was: " + circuitBreakerFailureThreshold);
        }
        if (bulkheadMaxConcurrentCalls < 1) {
            throw new IllegalStateException("bulkheadMaxConcurrentCalls must be >= 1, was: " + bulkheadMaxConcurrentCalls);
        }
        if (internalServiceKey == null || internalServiceKey.trim().length() < 16) {
            throw new IllegalStateException("internalServiceKey must be configured and have a minimum length of 16 characters for HMAC security.");
        }
    }

    @Data
    public static class ServiceEndpointConfig {
        /**
         * Base URL of the target service (e.g. "http://hirrapp-billing:8080").
         */
        private String baseUrl;

        /**
         * Optional service-specific connection timeout.
         */
        private Integer connectTimeoutMs;

        /**
         * Optional service-specific read timeout.
         */
        private Integer readTimeoutMs;

        public ServiceEndpointConfig() {
        }

        public ServiceEndpointConfig(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public static ServiceEndpointConfig valueOf(String baseUrl) {
            return new ServiceEndpointConfig(baseUrl);
        }

        public static ServiceEndpointConfig of(String baseUrl) {
            return new ServiceEndpointConfig(baseUrl);
        }
    }
}

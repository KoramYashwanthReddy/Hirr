package com.hyrrapp.modules.integration.adapter.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.resilience.IntegrationBulkheadService;
import com.hyrrapp.modules.integration.resilience.IntegrationCircuitBreaker;
import com.hyrrapp.modules.integration.resilience.IntegrationCircuitBreakerRegistry;
import com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.*;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.*;

/**
 * Enterprise Secure Resilient HTTP Client for Provider Adapters.
 * Features:
 * - Bounded connection and request timeouts
 * - SSRF Protection with strict domain allowlists and IP range validation via OutboundNetworkSecurityService
 * - Circuit Breaker pattern with per-provider scoping
 * - Bulkhead concurrency isolation per provider
 * - No redirect following (Redirect.NEVER) to prevent redirect SSRF attacks
 * - Header and payload secret redaction in logging
 * - Bounded, safe retries restricted strictly to idempotent requests
 * - Normalized AdapterException mapping
 */
@Slf4j
@Component
public class AdapterHttpClient {

    private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofMillis(5000);
    private static final Duration DEFAULT_READ_TIMEOUT = Duration.ofMillis(8000);
    private static final int MAX_IDEMPOTENT_RETRIES = 2;

    private static final Set<String> SENSITIVE_HEADERS = Set.of(
            "authorization", "x-api-key", "api-key", "token", "client_secret", "cookie", "set-cookie"
    );

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final OutboundNetworkSecurityService outboundSecurityService;
    private final IntegrationCircuitBreakerRegistry circuitBreakerRegistry;
    private final IntegrationBulkheadService bulkheadService;

    public AdapterHttpClient(ObjectMapper objectMapper) {
        this(objectMapper, new OutboundNetworkSecurityService(false),
                new IntegrationCircuitBreakerRegistry(5, 30, 3),
                new IntegrationBulkheadService(10));
    }

    @org.springframework.beans.factory.annotation.Autowired
    public AdapterHttpClient(ObjectMapper objectMapper,
                             OutboundNetworkSecurityService outboundSecurityService,
                             IntegrationCircuitBreakerRegistry circuitBreakerRegistry,
                             IntegrationBulkheadService bulkheadService) {
        this.objectMapper = objectMapper;
        this.outboundSecurityService = outboundSecurityService != null ? outboundSecurityService : new OutboundNetworkSecurityService(false);
        this.circuitBreakerRegistry = circuitBreakerRegistry != null ? circuitBreakerRegistry : new IntegrationCircuitBreakerRegistry(5, 30, 3);
        this.bulkheadService = bulkheadService != null ? bulkheadService : new IntegrationBulkheadService(10);
        HttpClient.Builder builder = HttpClient.newBuilder()
                .connectTimeout(DEFAULT_CONNECT_TIMEOUT);
        this.httpClient = this.outboundSecurityService.configureHttpClientBuilder(builder).build();
    }

    /**
     * Executes an HTTP request with SSRF validation, circuit breaker, bulkhead isolation, secret redaction, and bounded retries.
     */
    public HttpResponse<String> execute(HttpRequest.Builder requestBuilder,
                                        URI uri,
                                        List<String> allowedDomains,
                                        String providerId,
                                        String correlationId) {
        // 1. SSRF Domain and IP Range Validation
        validateDestination(uri, allowedDomains, providerId);

        // 2. Circuit Breaker and Bulkhead isolation per provider
        IntegrationCircuitBreaker circuitBreaker = circuitBreakerRegistry.getOrCreate(providerId);

        return bulkheadService.execute(providerId, () -> {
            return circuitBreaker.execute(() -> {
                return executeInternal(requestBuilder, uri, providerId, correlationId);
            });
        });
    }

    private HttpResponse<String> executeInternal(HttpRequest.Builder requestBuilder,
                                                 URI uri,
                                                 String providerId,
                                                 String correlationId) {
        HttpRequest request = requestBuilder
                .uri(uri)
                .timeout(DEFAULT_READ_TIMEOUT)
                .build();

        boolean isIdempotent = "GET".equalsIgnoreCase(request.method()) || "HEAD".equalsIgnoreCase(request.method());
        int attempts = 0;
        int maxAttempts = isIdempotent ? MAX_IDEMPOTENT_RETRIES : 1;

        long startTime = System.currentTimeMillis();
        logSafeRequest(request, providerId, correlationId);

        while (true) {
            attempts++;
            try {
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                long duration = System.currentTimeMillis() - startTime;
                logSafeResponse(response, providerId, duration, correlationId);

                int statusCode = response.statusCode();
                if (statusCode >= 200 && statusCode < 300) {
                    return response;
                }

                // Handle error status codes
                handleHttpError(response, providerId, correlationId);
                return response;

            } catch (HttpTimeoutException | SocketTimeoutException e) {
                if (attempts < maxAttempts) {
                    log.warn("Adapter [{}] timeout calling {}. Attempt {}/{} failed, retrying...",
                            providerId, uri.getHost(), attempts, maxAttempts);
                    sleepBackoff(attempts);
                    continue;
                }
                throw new AdapterTimeoutException(providerId,
                        "Timeout communicating with " + providerId + " at " + uri.getHost(), e, correlationId);

            } catch (IOException e) {
                if (attempts < maxAttempts && isIdempotent) {
                    log.warn("Adapter [{}] network error calling {}. Attempt {}/{} failed, retrying...",
                            providerId, uri.getHost(), attempts, maxAttempts);
                    sleepBackoff(attempts);
                    continue;
                }
                throw new AdapterException(AdapterErrorCode.PROVIDER_UNAVAILABLE, providerId,
                        "Network failure communicating with " + providerId + ": " + e.getMessage(), e, 503, correlationId, null);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AdapterException(AdapterErrorCode.INTERNAL_INTEGRATION_ERROR, providerId,
                        "Adapter request interrupted", e, 500, correlationId, null);
            }
        }
    }

    /**
     * Validates that the target URI host belongs to the allowed domains list and is not a private IP.
     */
    public void validateDestination(URI uri, List<String> allowedDomains, String providerId) {
        try {
            outboundSecurityService.validateDestination(uri, allowedDomains, "adapter:" + providerId);
        } catch (BusinessException be) {
            throw new AdapterException(AdapterErrorCode.SSRF_BLOCKED, providerId, be.getMessage());
        }
    }

    private void handleHttpError(HttpResponse<String> response, String providerId, String correlationId) {
        int code = response.statusCode();
        String body = response.body();

        if (code == 401) {
            boolean expired = body != null && (body.contains("token_expired") || body.contains("expired"));
            boolean revoked = body != null && (body.contains("token_revoked") || body.contains("revoked"));
            throw new AdapterAuthException(providerId, "External provider authentication failed: " + sanitizeSnippet(body),
                    expired, revoked, correlationId);
        }

        if (code == 403) {
            throw new AdapterException(AdapterErrorCode.INSUFFICIENT_EXTERNAL_PERMISSIONS, providerId,
                    "Provider permission denied (403): " + sanitizeSnippet(body), null, 403, correlationId, null);
        }

        if (code == 429) {
            Duration retryAfter = Duration.ofSeconds(60);
            Optional<String> retryHeader = response.headers().firstValue("Retry-After");
            if (retryHeader.isPresent()) {
                try {
                    retryAfter = Duration.ofSeconds(Long.parseLong(retryHeader.get()));
                } catch (NumberFormatException ignored) {}
            }
            throw new AdapterRateLimitException(providerId, "Provider rate limit exceeded (429)", retryAfter, correlationId);
        }

        if (code == 502 || code == 503 || code == 504) {
            throw new AdapterException(AdapterErrorCode.PROVIDER_UNAVAILABLE, providerId,
                    "Provider service temporarily unavailable (" + code + ")", null, code, correlationId, null);
        }

        if (code >= 400 && code < 500) {
            throw new AdapterException(AdapterErrorCode.INVALID_CONFIGURATION, providerId,
                    "Provider rejected request (" + code + "): " + sanitizeSnippet(body), null, code, correlationId, null);
        }

        throw new AdapterException(AdapterErrorCode.INVALID_PROVIDER_RESPONSE, providerId,
                "Unexpected provider error (" + code + "): " + sanitizeSnippet(body), null, code, correlationId, null);
    }

    private String sanitizeSnippet(String text) {
        if (text == null || text.isBlank()) {
            return "No response body";
        }
        String clean = text.replaceAll("(?i)(client_secret|token|password|key)=\\S+", "$1=***");
        return clean.length() > 200 ? clean.substring(0, 200) + "..." : clean;
    }

    private void logSafeRequest(HttpRequest request, String providerId, String correlationId) {
        if (log.isDebugEnabled()) {
            log.debug("HTTP OUT [{}] {} {} (correlation={})",
                    providerId, request.method(), request.uri().getHost() + request.uri().getPath(), correlationId);
        }
    }

    private void logSafeResponse(HttpResponse<?> response, String providerId, long durationMs, String correlationId) {
        if (log.isDebugEnabled()) {
            log.debug("HTTP IN [{}] status={} duration={}ms (correlation={})",
                    providerId, response.statusCode(), durationMs, correlationId);
        }
    }

    private void sleepBackoff(int attempt) {
        try {
            Thread.sleep(Math.min(1000L * attempt, 3000L));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

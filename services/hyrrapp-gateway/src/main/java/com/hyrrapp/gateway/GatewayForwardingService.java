package com.hyrrapp.gateway;

import com.hyrrapp.common.communication.InternalRestClientFactory;
import com.hyrrapp.common.communication.InternalServiceException;
import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.communication.resilience.BulkheadFullException;
import com.hyrrapp.common.communication.resilience.CircuitBreakerOpenException;
import com.hyrrapp.common.communication.resilience.ResilientInternalExecutor;
import com.hyrrapp.config.CorrelationContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
public class GatewayForwardingService {

    private final InternalRestClientFactory clientFactory;
    private final InternalServiceProperties internalProperties;
    private final GatewayProperties gatewayProperties;
    private final ResilientInternalExecutor resilientExecutor;
    private final GatewayPolicyResolver policyResolver;

    private static final List<String> FORWARDED_REQUEST_HEADERS = List.of(
            "Authorization", "Content-Type", "Accept", "X-Requested-With", "User-Agent",
            "X-Razorpay-Signature", "X-Razorpay-Event-Id", "X-Razorpay-Event",
            "X-Webhook-Signature", "X-Webhook-Timestamp",
            "X-Signature", "X-Event-Id",
            "X-Idempotency-Key", "Idempotency-Key"
    );

    private static final Set<String> HOP_BY_HOP_HEADERS = Set.of(
            "connection", "keep-alive", "proxy-authenticate", "proxy-authorization",
            "te", "trailer", "transfer-encoding", "upgrade"
    );

    public GatewayForwardingService(
            InternalRestClientFactory clientFactory,
            InternalServiceProperties internalProperties,
            GatewayProperties gatewayProperties) {
        this(clientFactory, internalProperties, gatewayProperties, new ResilientInternalExecutor(), new GatewayPolicyResolver(gatewayProperties));
    }

    @Autowired
    public GatewayForwardingService(
            InternalRestClientFactory clientFactory,
            InternalServiceProperties internalProperties,
            GatewayProperties gatewayProperties,
            @Autowired(required = false) ResilientInternalExecutor resilientExecutor,
            @Autowired(required = false) GatewayPolicyResolver policyResolver) {
        this.clientFactory = clientFactory;
        this.internalProperties = internalProperties;
        this.gatewayProperties = gatewayProperties;
        this.resilientExecutor = resilientExecutor != null ? resilientExecutor : new ResilientInternalExecutor();
        this.policyResolver = policyResolver != null ? policyResolver : new GatewayPolicyResolver(gatewayProperties);
    }

    public ResponseEntity<?> forward(GatewayRouteDefinition route, HttpMethod method, String subPath,
                                     HttpHeaders headers, byte[] body, String clientIp) {
        return forward(route, method, subPath, headers, body, clientIp, null);
    }

    public ResponseEntity<?> forward(GatewayRouteDefinition route, HttpMethod method, String subPath,
                                     HttpHeaders headers, byte[] body, String clientIp,
                                     GatewayUserPrincipal principal) {

        if ("local".equalsIgnoreCase(route.getTarget())) {
            throw new IllegalArgumentException("Cannot forward local route via HTTP proxy: " + route.getId());
        }

        String correlationId = CorrelationContext.getCorrelationId();

        boolean isIdempotent = (method == HttpMethod.GET || method == HttpMethod.PUT || method == HttpMethod.DELETE || method == HttpMethod.HEAD || method == HttpMethod.OPTIONS)
                || (headers != null && (headers.get("X-Idempotency-Key") != null || headers.get("Idempotency-Key") != null));

        try {
            int connectTimeout = policyResolver.resolveConnectTimeout(route);
            int readTimeout = policyResolver.resolveReadTimeout(route);
            RestClient client = clientFactory.createClient(route.getTarget(), connectTimeout, readTimeout);

            RestClient.RequestBodySpec spec = client.method(method)
                    .uri(subPath)
                    .header(CorrelationContext.HEADER_CORRELATION_ID, correlationId)
                    .header(CorrelationContext.HEADER_REQUEST_ID, correlationId);

            String traceparent = CorrelationContext.getTraceparent();
            if (traceparent != null && !traceparent.isBlank()) {
                spec.header(CorrelationContext.HEADER_TRACEPARENT, traceparent);
            }

            spec.header("X-Forwarded-For", clientIp != null ? clientIp : "127.0.0.1")
                    .header(InternalTenantContext.HEADER_CALLER_SERVICE, internalProperties.getLocalServiceName())
                    .header(InternalTenantContext.HEADER_INTERNAL_KEY, internalProperties.getInternalServiceKey());

            // Authoritative Identity Context injection from validated token
            if (principal != null) {
                if (principal.getUsername() != null) {
                    spec.header("X-Authenticated-User", principal.getUsername());
                }
                if (principal.getUserId() != null) {
                    spec.header("X-User-Id", String.valueOf(principal.getUserId()));
                }
                if (principal.getRole() != null) {
                    spec.header("X-User-Roles", principal.getRole());
                }
                if (principal.getTenantId() != null) {
                    spec.header("X-Tenant-Id", principal.getTenantId());
                    spec.header("X-Company-Id", principal.getTenantId());
                }
            }

            String verifiedTenant = InternalTenantContext.getTenantId();
            if (verifiedTenant != null && !verifiedTenant.isBlank()) {
                spec.header(InternalTenantContext.HEADER_TENANT_ID, verifiedTenant);
            }

            if (headers != null) {
                for (String headerName : FORWARDED_REQUEST_HEADERS) {
                    List<String> values = headers.get(headerName);
                    if (values != null && !values.isEmpty()) {
                        spec.header(headerName, values.toArray(new String[0]));
                    }
                }
            }

            if (body != null && body.length > 0) {
                spec.body(body);
            }

            ResponseEntity<byte[]> response = resilientExecutor.execute(
                    internalProperties.getLocalServiceName(),
                    route.getTarget(),
                    method,
                    isIdempotent,
                    () -> spec.retrieve().toEntity(byte[].class)
            );

            // Sanitize response headers (strip hop-by-hop headers)
            HttpHeaders sanitizedHeaders = new HttpHeaders();
            response.getHeaders().forEach((name, values) -> {
                if (!HOP_BY_HOP_HEADERS.contains(name.toLowerCase())) {
                    sanitizedHeaders.put(name, values);
                }
            });
            sanitizedHeaders.set(CorrelationContext.HEADER_CORRELATION_ID, correlationId);

            return new ResponseEntity<>(response.getBody(), sanitizedHeaders, response.getStatusCode());

        } catch (CircuitBreakerOpenException ex) {
            long retryAfterSeconds = Math.max(1, ex.getRemainingDuration().toSeconds());
            log.warn("Gateway forward circuit breaker OPEN for target {} on subPath {}: retry after {}s",
                    route.getTarget(), subPath, retryAfterSeconds);

            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.SERVICE_UNAVAILABLE.value())
                    .code("CIRCUIT_BREAKER_OPEN")
                    .message("Target service is temporarily unavailable (circuit open): " + route.getTarget())
                    .path(subPath)
                    .correlationId(correlationId)
                    .build();

            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("Retry-After", String.valueOf(retryAfterSeconds))
                    .body(error);

        } catch (BulkheadFullException ex) {
            log.warn("Gateway forward bulkhead saturated for target {} on subPath {}",
                    route.getTarget(), subPath);

            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.SERVICE_UNAVAILABLE.value())
                    .code("BULKHEAD_SATURATED")
                    .message("Concurrency limit reached for downstream service: " + route.getTarget())
                    .path(subPath)
                    .correlationId(correlationId)
                    .build();

            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(error);

        } catch (InternalServiceException ex) {
            int statusCode = ex.getHttpStatus() != null ? ex.getHttpStatus().value() : HttpStatus.BAD_GATEWAY.value();
            log.warn("Gateway forward returned downstream error for target {} on subPath {}: [{}] {}",
                    route.getTarget(), subPath, statusCode, ex.getMessage());

            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(statusCode)
                    .code("GATEWAY_DOWNSTREAM_ERROR")
                    .message("Downstream service error: " + ex.getMessage())
                    .path(subPath)
                    .correlationId(correlationId)
                    .build();

            return ResponseEntity.status(statusCode).body(error);
        } catch (org.springframework.web.client.ResourceAccessException ex) {
            boolean isTimeout = isTimeoutException(ex);
            if (isTimeout) {
                log.warn("Gateway forward upstream TIMEOUT for target {} on subPath {}: {}",
                        route.getTarget(), subPath, ex.getMessage());

                GatewayErrorResponse error = GatewayErrorResponse.builder()
                        .timestamp(Instant.now())
                        .status(HttpStatus.GATEWAY_TIMEOUT.value())
                        .code("GATEWAY_UPSTREAM_TIMEOUT")
                        .message("Upstream service timed out waiting for response from: " + route.getTarget())
                        .path(subPath)
                        .correlationId(correlationId)
                        .build();

                return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(error);
            } else {
                log.error("Gateway forward connection failure for target {} on subPath {}: {}",
                        route.getTarget(), subPath, ex.getMessage());

                GatewayErrorResponse error = GatewayErrorResponse.builder()
                        .timestamp(Instant.now())
                        .status(HttpStatus.BAD_GATEWAY.value())
                        .code("GATEWAY_ROUTING_FAILURE")
                        .message("Gateway could not establish connection to target: " + route.getTarget())
                        .path(subPath)
                        .correlationId(correlationId)
                        .build();

                return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
            }
        } catch (Exception ex) {
            boolean isTimeout = isTimeoutException(ex);
            if (isTimeout) {
                log.warn("Gateway forward upstream TIMEOUT for target {} on subPath {}: {}",
                        route.getTarget(), subPath, ex.getMessage());

                GatewayErrorResponse error = GatewayErrorResponse.builder()
                        .timestamp(Instant.now())
                        .status(HttpStatus.GATEWAY_TIMEOUT.value())
                        .code("GATEWAY_UPSTREAM_TIMEOUT")
                        .message("Upstream service timed out waiting for response from: " + route.getTarget())
                        .path(subPath)
                        .correlationId(correlationId)
                        .build();

                return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(error);
            }

            log.error("Gateway forward failed with connectivity failure for target {} on subPath {}: {}",
                    route.getTarget(), subPath, ex.getMessage());

            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.BAD_GATEWAY.value())
                    .code("GATEWAY_ROUTING_FAILURE")
                    .message("Gateway could not establish connection to target: " + route.getTarget())
                    .path(subPath)
                    .correlationId(correlationId)
                    .build();

            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
        }
    }

    private boolean isTimeoutException(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof java.net.SocketTimeoutException
                    || current instanceof java.net.http.HttpTimeoutException
                    || current instanceof java.util.concurrent.TimeoutException) {
                return true;
            }
            String msg = current.getMessage();
            if (msg != null) {
                String lower = msg.toLowerCase();
                if (lower.contains("timed out") || lower.contains("timeout") || lower.contains("time out")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}

package com.hyrrapp.gateway;

import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.config.CorrelationContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Universal Reverse-Proxy Dispatcher Controller for HirrApp API Gateway.
 * Intercepts incoming client requests across mapped routes, prevents loopback,
 * blocks direct access to internal endpoints, and forwards requests to target microservices.
 */
@Slf4j
@RestController
public class GatewayDispatcherController {

    private final GatewayRouteRegistry routeRegistry;
    private final GatewayForwardingService forwardingService;
    private final GatewayProperties properties;
    private final GatewayJwtValidator jwtValidator;
    private final com.hyrrapp.gateway.ratelimit.GatewayRateLimiter rateLimiter;
    private final GatewayPolicyResolver policyResolver;
    private final GatewayConcurrencyManager concurrencyManager;

    public GatewayDispatcherController(
            GatewayRouteRegistry routeRegistry,
            GatewayForwardingService forwardingService,
            GatewayProperties properties,
            GatewayJwtValidator jwtValidator) {
        this(routeRegistry, forwardingService, properties, jwtValidator, null, null, null);
    }

    public GatewayDispatcherController(
            GatewayRouteRegistry routeRegistry,
            GatewayForwardingService forwardingService,
            GatewayProperties properties,
            GatewayJwtValidator jwtValidator,
            com.hyrrapp.gateway.ratelimit.GatewayRateLimiter rateLimiter) {
        this(routeRegistry, forwardingService, properties, jwtValidator, rateLimiter, null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public GatewayDispatcherController(
            GatewayRouteRegistry routeRegistry,
            GatewayForwardingService forwardingService,
            GatewayProperties properties,
            GatewayJwtValidator jwtValidator,
            @org.springframework.beans.factory.annotation.Autowired(required = false) com.hyrrapp.gateway.ratelimit.GatewayRateLimiter rateLimiter,
            @org.springframework.beans.factory.annotation.Autowired(required = false) GatewayPolicyResolver policyResolver,
            @org.springframework.beans.factory.annotation.Autowired(required = false) GatewayConcurrencyManager concurrencyManager) {
        this.routeRegistry = routeRegistry;
        this.forwardingService = forwardingService;
        this.properties = properties;
        this.jwtValidator = jwtValidator;
        this.rateLimiter = rateLimiter;
        this.policyResolver = policyResolver != null ? policyResolver : new GatewayPolicyResolver(properties);
        this.concurrencyManager = concurrencyManager != null ? concurrencyManager : new GatewayConcurrencyManager(properties, null);
    }

    @RequestMapping(value = {
            "/api/**",
            "/internal/**"
    })
    public ResponseEntity<?> dispatch(
            HttpServletRequest request,
            HttpMethod method,
            @RequestHeader(required = false) HttpHeaders headers,
            @RequestBody(required = false) byte[] body) {

        String uri = request.getRequestURI();
        String correlationId = CorrelationContext.getCorrelationId();

        // 1. URL Length Limit (HTTP 414)
        if (uri.length() > properties.getLimits().getMaxUriLength()) {
            log.warn("Request URI length {} exceeds maximum allowed {} chars: {}",
                    uri.length(), properties.getLimits().getMaxUriLength(), uri.substring(0, Math.min(uri.length(), 100)));
            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.URI_TOO_LONG.value())
                    .code("URI_TOO_LONG")
                    .message("Request URI exceeds maximum allowed length of " + properties.getLimits().getMaxUriLength() + " characters")
                    .path(uri.substring(0, Math.min(uri.length(), 256)))
                    .correlationId(correlationId)
                    .build();
            return ResponseEntity.status(HttpStatus.URI_TOO_LONG).body(error);
        }

        // 2. Header Size Limit (HTTP 431)
        long totalHeaderSize = calculateHeadersSize(headers);
        if (totalHeaderSize > properties.getLimits().getMaxHeaderSizeBytes()) {
            log.warn("Request headers size {} exceeds maximum allowed {} bytes for URI: {}",
                    totalHeaderSize, properties.getLimits().getMaxHeaderSizeBytes(), uri);
            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(431) // Request Header Fields Too Large
                    .code("HEADERS_TOO_LARGE")
                    .message("Request headers exceed maximum allowed size of " + properties.getLimits().getMaxHeaderSizeBytes() + " bytes")
                    .path(uri)
                    .correlationId(correlationId)
                    .build();
            return ResponseEntity.status(431).body(error);
        }

        // 3. Block direct external calls to internal endpoints
        if (uri.startsWith("/internal/") || (properties.isBlockDirectInternalAccess() && uri.contains("/internal/"))) {
            log.warn("Blocked direct external access attempt to internal endpoint: {} from {}", uri, request.getRemoteAddr());
            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.FORBIDDEN.value())
                    .code("GATEWAY_FORBIDDEN")
                    .message("Direct external access to internal endpoints is blocked")
                    .path(uri)
                    .correlationId(correlationId)
                    .build();
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error);
        }

        // 4. Resolve route from registry with specificity comparison
        Optional<GatewayRouteDefinition> routeOpt = routeRegistry.matchRoute(uri);
        if (routeOpt.isEmpty()) {
            log.warn("No gateway route registered for path: {}", uri);
            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.NOT_FOUND.value())
                    .code("GATEWAY_ROUTE_NOT_FOUND")
                    .message("No gateway route registered for path: " + uri)
                    .path(uri)
                    .correlationId(correlationId)
                    .build();
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
        }

        GatewayRouteDefinition route = routeOpt.get();

        // 5. Destination Validation: Verify approved backend targets (AC-05)
        String target = route.getTarget() != null ? route.getTarget().toLowerCase() : "";
        if (!properties.getApprovedTargets().contains(target)) {
            log.error("Unauthorized downstream target requested: '{}' for route {}", target, route.getId());
            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.BAD_GATEWAY.value())
                    .code("GATEWAY_INVALID_TARGET")
                    .message("Target destination is not an approved backend service: " + target)
                    .path(uri)
                    .correlationId(correlationId)
                    .build();
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
        }

        // 6. Prevent self-forwarding loopback
        if ("gateway".equalsIgnoreCase(route.getTarget()) || "local".equalsIgnoreCase(route.getTarget())) {
            log.error("Routing loop prevented: target is local/gateway for route id: {}", route.getId());
            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.BAD_GATEWAY.value())
                    .code("GATEWAY_LOOP_PREVENTED")
                    .message("Route target loop detected for: " + route.getId())
                    .path(uri)
                    .correlationId(correlationId)
                    .build();
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
        }

        // 7. Request Body Size Limit Check (HTTP 413) (AC-10, AC-11, AC-18)
        long maxBodySize = policyResolver.resolveMaxBodySize(route);
        long declaredContentLength = request.getContentLengthLong();
        if (declaredContentLength > maxBodySize || (body != null && body.length > maxBodySize)) {
            log.warn("Request payload rejected: declared={}, actual={}, limit={} bytes for route {}",
                    declaredContentLength, body != null ? body.length : 0, maxBodySize, route.getId());
            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.PAYLOAD_TOO_LARGE.value())
                    .code("PAYLOAD_TOO_LARGE")
                    .message("Request payload exceeds allowed limit of " + maxBodySize + " bytes for route: " + route.getId())
                    .path(uri)
                    .correlationId(correlationId)
                    .build();
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(error);
        }

        // 8. JWT Authentication & Role Metadata Enforcement at Perimeter
        GatewayUserPrincipal principal = null;
        String authHeader = headers != null ? headers.getFirst("Authorization") : null;
        String token = jwtValidator.extractBearerToken(authHeader);

        if (route.isAuthRequired()) {
            if (token == null) {
                log.warn("Blocked unauthenticated request to protected route {} [route: {}]", uri, route.getId());
                GatewayErrorResponse error = GatewayErrorResponse.builder()
                        .timestamp(Instant.now())
                        .status(HttpStatus.UNAUTHORIZED.value())
                        .code("GATEWAY_UNAUTHORIZED")
                        .message("Authentication required: Missing or empty Authorization Bearer token")
                        .path(uri)
                        .correlationId(correlationId)
                        .build();
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
            }

            GatewayJwtValidationResult validationResult = jwtValidator.validateToken(token);
            if (!validationResult.isValid()) {
                log.warn("Blocked request with invalid JWT to protected route {}: {}", uri, validationResult.getErrorMessage());
                GatewayErrorResponse error = GatewayErrorResponse.builder()
                        .timestamp(Instant.now())
                        .status(HttpStatus.UNAUTHORIZED.value())
                        .code("GATEWAY_UNAUTHORIZED")
                        .message(validationResult.getErrorMessage())
                        .path(uri)
                        .correlationId(correlationId)
                        .build();
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
            }

            principal = validationResult.getPrincipal();

            // Role & Authority Enforcement
            List<String> rolesAllowed = route.getRolesAllowed();
            if (rolesAllowed != null && !rolesAllowed.isEmpty()) {
                if (principal == null || !principal.hasAnyRole(rolesAllowed)) {
                    log.warn("Blocked request to route {} with insufficient role: required={}, current={}",
                            uri, rolesAllowed, principal != null ? principal.getRole() : "none");
                    GatewayErrorResponse error = GatewayErrorResponse.builder()
                            .timestamp(Instant.now())
                            .status(HttpStatus.FORBIDDEN.value())
                            .code("GATEWAY_FORBIDDEN")
                            .message("Access denied: insufficient authority for route: " + route.getId())
                            .path(uri)
                            .correlationId(correlationId)
                            .build();
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error);
                }
            }
        } else if (token != null) {
            // Optional token extraction for public endpoints
            GatewayJwtValidationResult optResult = jwtValidator.validateToken(token);
            if (optResult.isValid()) {
                principal = optResult.getPrincipal();
            }
        }

        // 9. Distributed Edge Rate Limiting (Module 12)
        com.hyrrapp.gateway.ratelimit.RateLimitResult rateResult = null;
        if (rateLimiter != null) {
            rateResult = rateLimiter.evaluate(request, route, principal, body);
            if (!rateResult.isAllowed()) {
                GatewayErrorResponse error = GatewayErrorResponse.builder()
                        .timestamp(Instant.now())
                        .status(HttpStatus.TOO_MANY_REQUESTS.value())
                        .code("RATE_LIMIT_EXCEEDED")
                        .message("Rate limit exceeded for tier '" + rateResult.getTier() + "'. Please retry after " + rateResult.getResetSeconds() + " seconds.")
                        .path(uri)
                        .correlationId(correlationId)
                        .build();

                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .header("Retry-After", String.valueOf(rateResult.getResetSeconds()))
                        .header("X-RateLimit-Limit", String.valueOf(rateResult.getLimit()))
                        .header("X-RateLimit-Remaining", "0")
                        .header("X-RateLimit-Reset", String.valueOf(rateResult.getResetSeconds()))
                        .body(error);
            }
        }

        // 10. Concurrency Permit Acquisition and Safe Forwarding (AC-14, AC-15, AC-16)
        GatewayConcurrencyManager.Permit permit = null;
        try {
            permit = concurrencyManager.acquirePermit(route.getTarget());
        } catch (GatewayCapacityExhaustedException ex) {
            log.warn("Gateway concurrency capacity exhausted for target {}: {}", route.getTarget(), ex.getMessage());
            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.SERVICE_UNAVAILABLE.value())
                    .code("GATEWAY_CAPACITY_EXHAUSTED")
                    .message("Gateway concurrency capacity exhausted for target: " + route.getTarget())
                    .path(uri)
                    .correlationId(correlationId)
                    .build();
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("Retry-After", "2")
                    .body(error);
        }

        try {
            // Construct path preserving query string
            String subPath = uri;
            String queryString = request.getQueryString();
            if (queryString != null && !queryString.isBlank()) {
                subPath = subPath + "?" + queryString;
            }

            // Forward request to target downstream microservice with authoritative identity
            ResponseEntity<?> response = forwardingService.forward(route, method, subPath, headers, body, request.getRemoteAddr(), principal);

            // Attach rate-limit metadata headers if evaluated
            if (rateResult != null) {
                HttpHeaders responseHeaders = new HttpHeaders();
                responseHeaders.addAll(response.getHeaders());
                responseHeaders.set("X-RateLimit-Limit", String.valueOf(rateResult.getLimit()));
                responseHeaders.set("X-RateLimit-Remaining", String.valueOf(rateResult.getRemaining()));
                responseHeaders.set("X-RateLimit-Reset", String.valueOf(rateResult.getResetSeconds()));
                return new ResponseEntity<>(response.getBody(), responseHeaders, response.getStatusCode());
            }

            return response;
        } finally {
            if (permit != null) {
                permit.close();
            }
        }
    }

    private long calculateHeadersSize(HttpHeaders headers) {
        if (headers == null) return 0;
        long[] total = new long[1];
        headers.forEach((key, values) -> {
            if (key != null) total[0] += key.length();
            if (values != null) {
                for (String val : values) {
                    if (val != null) total[0] += val.length();
                }
            }
        });
        return total[0];
    }
}

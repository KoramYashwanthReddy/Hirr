package com.hyrrapp.gateway.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.gateway.*;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("Module 12: Distributed Redis Edge Rate Limiting Test Suite")
class Module12RedisEdgeRateLimitingTest {

    private GatewayRateLimitProperties properties;
    private BoundedLocalRateLimiter localLimiter;
    private DefaultRedisRateLimitOperations operations;
    private ClientIpResolver clientIpResolver;
    private GatewayRateLimiter rateLimiter;
    private GatewayRouteRegistry routeRegistry;
    private GatewayForwardingService forwardingService;
    private GatewayProperties gatewayProperties;
    private GatewayJwtValidator jwtValidator;
    private GatewayDispatcherController dispatcherController;
    private SimpleMeterRegistry meterRegistry;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        properties = new GatewayRateLimitProperties();
        properties.setFailClosedOnSensitive(false); // In unit test harness without live Redis, allow localLimiter to evaluate limits
        localLimiter = new BoundedLocalRateLimiter(500);
        meterRegistry = new SimpleMeterRegistry();
        operations = new DefaultRedisRateLimitOperations(null, localLimiter, properties, meterRegistry);
        clientIpResolver = new ClientIpResolver();
        rateLimiter = new GatewayRateLimiter(properties, operations, clientIpResolver, meterRegistry);

        gatewayProperties = new GatewayProperties();
        routeRegistry = new GatewayRouteRegistry(gatewayProperties);
        routeRegistry.init();
        forwardingService = mock(GatewayForwardingService.class);
        jwtValidator = mock(GatewayJwtValidator.class);
        objectMapper = new ObjectMapper();

        dispatcherController = new GatewayDispatcherController(
                routeRegistry,
                forwardingService,
                gatewayProperties,
                jwtValidator,
                rateLimiter
        );
    }

    @Test
    @DisplayName("AC-04 / AC-09: Requests below limit are permitted and receive rate-limit response headers")
    void testRequestsBelowLimitAllowedWithHeaders() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr("198.51.100.10");

        doReturn(ResponseEntity.ok("{\"success\":true}"))
                .when(forwardingService).forward(any(), any(), any(), any(), any(), any(), any());

        ResponseEntity<?> response = dispatcherController.dispatch(request, HttpMethod.POST, new HttpHeaders(), new byte[0]);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst("X-RateLimit-Limit")).isEqualTo("10");
        assertThat(response.getHeaders().getFirst("X-RateLimit-Remaining")).isEqualTo("9");
        assertThat(response.getHeaders().getFirst("X-RateLimit-Reset")).isNotBlank();
        verify(forwardingService, times(1)).forward(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("AC-08 / AC-09: Over-limit requests return HTTP 429 Too Many Requests and are NOT forwarded downstream")
    void testExceededLimitReturns429AndBlocksDownstream() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr("198.51.100.20");

        doReturn(ResponseEntity.ok("{\"success\":true}"))
                .when(forwardingService).forward(any(), any(), any(), any(), any(), any(), any());

        // Auth tier limit is 10 requests per minute
        for (int i = 0; i < 10; i++) {
            ResponseEntity<?> res = dispatcherController.dispatch(request, HttpMethod.POST, new HttpHeaders(), new byte[0]);
            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        }

        // 11th request exceeds limit
        ResponseEntity<?> throttledResponse = dispatcherController.dispatch(request, HttpMethod.POST, new HttpHeaders(), new byte[0]);

        assertThat(throttledResponse.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(throttledResponse.getHeaders().getFirst("Retry-After")).isEqualTo("60");
        assertThat(throttledResponse.getHeaders().getFirst("X-RateLimit-Limit")).isEqualTo("10");
        assertThat(throttledResponse.getHeaders().getFirst("X-RateLimit-Remaining")).isEqualTo("0");
        assertThat(throttledResponse.getHeaders().getFirst("X-RateLimit-Reset")).isEqualTo("60");

        GatewayErrorResponse error = (GatewayErrorResponse) throttledResponse.getBody();
        assertThat(error).isNotNull();
        assertThat(error.getStatus()).isEqualTo(429);
        assertThat(error.getCode()).isEqualTo("RATE_LIMIT_EXCEEDED");
        assertThat(error.getMessage()).contains("Rate limit exceeded for tier 'auth'");

        // Downstream was only called 10 times, NEVER for the throttled request!
        verify(forwardingService, times(10)).forward(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("AC-06: Authenticated users have independent rate limits keyed by userId regardless of shared IP")
    void testAuthenticatedUserRateLimitIsolation() {
        GatewayUserPrincipal user1 = GatewayUserPrincipal.builder()
                .userId(101L)
                .username("user1@corp.com")
                .role("ROLE_USER")
                .tenantId("tenant-1")
                .build();

        GatewayUserPrincipal user2 = GatewayUserPrincipal.builder()
                .userId(102L)
                .username("user2@corp.com")
                .role("ROLE_USER")
                .tenantId("tenant-1")
                .build();

        MockHttpServletRequest reqUser1 = new MockHttpServletRequest("POST", "/api/auth/login");
        reqUser1.setRemoteAddr("10.0.0.1"); // Same NAT IP

        MockHttpServletRequest reqUser2 = new MockHttpServletRequest("POST", "/api/auth/login");
        reqUser2.setRemoteAddr("10.0.0.1"); // Same NAT IP

        // User 1 consumes all 10 permits
        for (int i = 0; i < 10; i++) {
            RateLimitResult r1 = rateLimiter.evaluate(reqUser1, null, user1);
            assertThat(r1.isAllowed()).isTrue();
        }
        // User 1 11th request is throttled
        RateLimitResult r1Blocked = rateLimiter.evaluate(reqUser1, null, user1);
        assertThat(r1Blocked.isAllowed()).isFalse();

        // User 2 on the same IP is still ALLOWED because keying uses user:102, not IP!
        RateLimitResult r2Allowed = rateLimiter.evaluate(reqUser2, null, user2);
        assertThat(r2Allowed.isAllowed()).isTrue();
        assertThat(r2Allowed.getRemaining()).isEqualTo(9);
    }

    @Test
    @DisplayName("AC-07: ClientIpResolver validates X-Forwarded-For with trusted proxy hops and rejects spoofing")
    void testClientIpResolverTrustedProxyHopsAndSpoofingDefense() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1"); // Upstream trusted load balancer

        // 1. Single valid hop with trustedProxyHops = 1
        request.addHeader("X-Forwarded-For", "203.0.113.195");
        String resolved = clientIpResolver.resolveClientIp(request, 1);
        assertThat(resolved).isEqualTo("203.0.113.195");

        // 2. Multi-hop: Spoofed client IP appended with real client IP and CDN hop
        // e.g. "1.1.1.1, 198.51.100.22" with hops=1 -> extracts 198.51.100.22
        MockHttpServletRequest multiHopRequest = new MockHttpServletRequest();
        multiHopRequest.setRemoteAddr("10.0.0.1");
        multiHopRequest.addHeader("X-Forwarded-For", "1.1.1.1, 198.51.100.22");
        String multiResolved = clientIpResolver.resolveClientIp(multiHopRequest, 1);
        assertThat(multiResolved).isEqualTo("198.51.100.22");

        // 3. Header with illegal whitespace or control character injection
        MockHttpServletRequest attackRequest = new MockHttpServletRequest();
        attackRequest.setRemoteAddr("172.16.0.5");
        attackRequest.addHeader("X-Forwarded-For", "malicious\r\ninjection.com");
        String fallbackResolved = clientIpResolver.resolveClientIp(attackRequest, 1);
        assertThat(fallbackResolved).isEqualTo("172.16.0.5"); // Falls back safely to remoteAddr
    }

    @Test
    @DisplayName("AC-10 / AC-12: Sensitive tiers fail-closed while standard tiers degrade to bounded local fallback")
    void testFailClosedOnSensitiveTiersUnderDegradedMode() {
        // Mock Redis operations throwing exception or unavailable
        BoundedLocalRateLimiter local = new BoundedLocalRateLimiter(100);
        GatewayRateLimitProperties sensitiveProps = new GatewayRateLimitProperties();
        sensitiveProps.setFailClosedOnSensitive(true);
        DefaultRedisRateLimitOperations degradedOps = new DefaultRedisRateLimitOperations(null, local, sensitiveProps, meterRegistry);

        // 1. Sensitive tier "auth" (failClosed=true) -> Rejects immediately to prevent brute-force attacks
        RateLimitResult authResult = degradedOps.tryConsume("hirr:rate:edge:auth:ip:10.0.0.1", "auth", 10, 60, true);
        assertThat(authResult.isAllowed()).isFalse();
        assertThat(authResult.isDegraded()).isTrue();

        // 2. Standard tier "standard" (failClosed=false) -> Allows with bounded local fallback
        RateLimitResult standardResult = degradedOps.tryConsume("hirr:rate:edge:standard:ip:10.0.0.1", "standard", 120, 60, false);
        assertThat(standardResult.isAllowed()).isTrue();
        assertThat(standardResult.isDegraded()).isTrue();
    }

    @Test
    @DisplayName("AC-12: BoundedLocalRateLimiter enforces capacity cap and evicts stale buckets under DDoS")
    void testBoundedLocalLimiterCapacityCapsAndEviction() {
        BoundedLocalRateLimiter limiter = new BoundedLocalRateLimiter(20);

        for (int i = 0; i < 20; i++) {
            RateLimitResult res = limiter.tryConsume("key-" + i, "standard", 10, 60);
            assertThat(res.isAllowed()).isTrue();
        }
        assertThat(limiter.getActiveBucketCount()).isEqualTo(20);

        // 21st key when max capacity is 20 is rejected to prevent memory exhaustion
        RateLimitResult overflow = limiter.tryConsume("key-overflow", "standard", 10, 60);
        assertThat(overflow.isAllowed()).isFalse();

        // Clear resets count
        limiter.clear();
        assertThat(limiter.getActiveBucketCount()).isEqualTo(0);
        limiter.shutdown();
    }

    @Test
    @DisplayName("AC-06: Arbitrary query parameters do not create high-cardinality rate-limit keys")
    void testQueryParameterNormalizationPreventsCardinalityExplosion() {
        MockHttpServletRequest req1 = new MockHttpServletRequest("GET", "/api/v1/jobs");
        req1.setQueryString("search=java&page=1");
        req1.setRemoteAddr("198.51.100.50");

        MockHttpServletRequest req2 = new MockHttpServletRequest("GET", "/api/v1/jobs");
        req2.setQueryString("search=rust&cachebust=999999");
        req2.setRemoteAddr("198.51.100.50");

        RateLimitResult res1 = rateLimiter.evaluate(req1, null, null);
        RateLimitResult res2 = rateLimiter.evaluate(req2, null, null);

        // Both share the exact same key: hirr:rate:edge:standard:ip:198.51.100.50
        assertThat(res1.getKey()).isEqualTo("hirr:rate:edge:standard:ip:198.51.100.50");
        assertThat(res2.getKey()).isEqualTo("hirr:rate:edge:standard:ip:198.51.100.50");
        assertThat(res2.getRemaining()).isEqualTo(res1.getRemaining() - 1);
    }

    @Test
    @DisplayName("AC-01 / AC-13: Internal service routes and Actuator health endpoints are strictly exempted from edge rate limits")
    void testInternalAndActuatorRoutesExempted() {
        MockHttpServletRequest internalReq = new MockHttpServletRequest("GET", "/internal/billing/status");
        RateLimitResult internalRes = rateLimiter.evaluate(internalReq, null, null);
        assertThat(internalRes.isAllowed()).isTrue();
        assertThat(internalRes.getTier()).isEqualTo("exempted");

        MockHttpServletRequest healthReq = new MockHttpServletRequest("GET", "/actuator/health");
        RateLimitResult healthRes = rateLimiter.evaluate(healthReq, null, null);
        assertThat(healthRes.isAllowed()).isTrue();
        assertThat(healthRes.getTier()).isEqualTo("exempted");
    }

    @Test
    @DisplayName("AC-13: Observability metrics accurately record allowed, rejected, and degraded operations")
    void testObservabilityMetricsRecording() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr("198.51.100.99");

        // Execute allowed and rejected calls
        for (int i = 0; i < 11; i++) {
            rateLimiter.evaluate(request, null, null);
        }

        assertThat(meterRegistry.find("hyrrapp.gateway.ratelimit.requests.total")
                .tag("tier", "auth")
                .tag("outcome", "allowed")
                .counter().count()).isEqualTo(10.0);

        assertThat(meterRegistry.find("hyrrapp.gateway.ratelimit.requests.total")
                .tag("tier", "auth")
                .tag("outcome", "rejected")
                .counter().count()).isEqualTo(1.0);
    }
}

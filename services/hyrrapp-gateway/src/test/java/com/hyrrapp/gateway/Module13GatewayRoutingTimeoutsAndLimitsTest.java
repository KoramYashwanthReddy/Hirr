package com.hyrrapp.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.client.ResourceAccessException;

import java.net.SocketTimeoutException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("Module 13: Gateway Routing, Timeouts & Resource Limits Test Suite")
class Module13GatewayRoutingTimeoutsAndLimitsTest {

    @Test
    void companyFormRoutesStayOnCoreDuringJobsCutover() {
        GatewayProperties cutover = new GatewayProperties();
        cutover.setCutoverJobs(true);
        GatewayRouteRegistry registry = new GatewayRouteRegistry(cutover);
        registry.init();

        for (String path : List.of(
                "/api/company/202/forms", "/api/company/202/forms/templates",
                "/api/company/202/forms/from-template",
                "/api/v1/company/202/forms", "/api/v1/company/202/forms/templates")) {
            GatewayRouteDefinition route = registry.matchRoute(path).orElseThrow();
            assertThat(route.getTarget()).isEqualTo("core");
            assertThat(route.isAuthRequired()).isTrue();
        }
        assertThat(registry.matchRoute("/api/v1/jobs/55").orElseThrow().getTarget()).isEqualTo("jobs");
    }

    private GatewayProperties properties;
    private GatewayRouteRegistry routeRegistry;
    private GatewayForwardingService forwardingService;
    private GatewayJwtValidator jwtValidator;
    private GatewayPolicyResolver policyResolver;
    private GatewayConcurrencyManager concurrencyManager;
    private GatewayDispatcherController dispatcherController;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        properties = new GatewayProperties();
        routeRegistry = new GatewayRouteRegistry(properties);
        routeRegistry.init();

        forwardingService = mock(GatewayForwardingService.class);
        jwtValidator = mock(GatewayJwtValidator.class);
        policyResolver = new GatewayPolicyResolver(properties);
        concurrencyManager = new GatewayConcurrencyManager(properties, null);
        objectMapper = new ObjectMapper();

        dispatcherController = new GatewayDispatcherController(
                routeRegistry,
                forwardingService,
                properties,
                jwtValidator,
                null,
                policyResolver,
                concurrencyManager
        );
    }

    @Test
    @DisplayName("AC-04: Deterministic route specificity matching selects most specific route over broad wildcards")
    void testDeterministicRouteSpecificityMatching() {
        // Register a more specific child route
        GatewayRouteDefinition specificFormRoute = GatewayRouteDefinition.builder()
                .id("jobs-form-definition")
                .pathPattern("/api/v1/jobs/form/**")
                .target("jobs")
                .authRequired(false)
                .timeoutProfile("STANDARD_API")
                .bodyLimitProfile("FORM")
                .enabled(true)
                .build();
        routeRegistry.registerRoute("jobs-form-definition", specificFormRoute);

        // Path matches both "/api/v1/jobs/**" and "/api/v1/jobs/form/**"
        var matched = routeRegistry.matchRoute("/api/v1/jobs/form/schema");

        assertThat(matched).isPresent();
        assertThat(matched.get().getId()).isEqualTo("jobs-form-definition");
        assertThat(matched.get().getTarget()).isEqualTo("jobs");
    }

    @Test
    @DisplayName("AC-05: Destination validation blocks routing to unapproved downstream targets")
    void testDestinationValidationBlocksUnapprovedTargets() {
        GatewayRouteDefinition untrustedRoute = GatewayRouteDefinition.builder()
                .id("untrusted-target-route")
                .pathPattern("/api/v1/untrusted/**")
                .target("malicious-external-proxy")
                .authRequired(false)
                .enabled(true)
                .build();
        routeRegistry.registerRoute("untrusted-target-route", untrustedRoute);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/untrusted/data");
        ResponseEntity<?> response = dispatcherController.dispatch(request, HttpMethod.GET, new HttpHeaders(), new byte[0]);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        GatewayErrorResponse error = (GatewayErrorResponse) response.getBody();
        assertThat(error).isNotNull();
        assertThat(error.getCode()).isEqualTo("GATEWAY_INVALID_TARGET");
        assertThat(error.getMessage()).contains("Target destination is not an approved backend service");
        verifyNoInteractions(forwardingService);
    }

    @Test
    @DisplayName("AC-06 / AC-07: GatewayPolicyResolver correctly resolves route-specific and profile timeouts")
    void testPolicyResolverTimeouts() {
        // Fast API
        GatewayRouteDefinition authRoute = routeRegistry.findRoute("auth").orElseThrow();
        assertThat(policyResolver.resolveConnectTimeout(authRoute)).isEqualTo(1000);
        assertThat(policyResolver.resolveReadTimeout(authRoute)).isEqualTo(2000);

        // Complex API
        GatewayRouteDefinition analyticsRoute = routeRegistry.findRoute("analytics").orElseThrow();
        assertThat(policyResolver.resolveConnectTimeout(analyticsRoute)).isEqualTo(3000);
        assertThat(policyResolver.resolveReadTimeout(analyticsRoute)).isEqualTo(8000);

        // Explicit override
        GatewayRouteDefinition customRoute = GatewayRouteDefinition.builder()
                .id("custom-timeout")
                .connectTimeoutMs(4500)
                .readTimeoutMs(12000)
                .build();
        assertThat(policyResolver.resolveConnectTimeout(customRoute)).isEqualTo(4500);
        assertThat(policyResolver.resolveReadTimeout(customRoute)).isEqualTo(12000);
    }

    @Test
    @DisplayName("AC-08: Upstream timeout returns HTTP 504 Gateway Timeout with standardized GatewayErrorResponse")
    void testUpstreamTimeoutReturns504() {
        GatewayRouteDefinition route = routeRegistry.findRoute("auth").orElseThrow();

        // Simulate RestClient throwing ResourceAccessException caused by SocketTimeoutException
        var clientFactory = mock(com.hyrrapp.common.communication.InternalRestClientFactory.class);
        var internalProps = new com.hyrrapp.common.communication.InternalServiceProperties();
        GatewayForwardingService realForwardingService = new GatewayForwardingService(
                clientFactory,
                internalProps,
                properties,
                null,
                policyResolver
        );

        when(clientFactory.createClient(any(), any(), any()))
                .thenThrow(new ResourceAccessException("I/O error: Read timed out", new SocketTimeoutException("Read timed out")));

        ResponseEntity<?> response = realForwardingService.forward(route, HttpMethod.POST, "/api/auth/login", new HttpHeaders(), new byte[0], "127.0.0.1", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
        GatewayErrorResponse error = (GatewayErrorResponse) response.getBody();
        assertThat(error).isNotNull();
        assertThat(error.getStatus()).isEqualTo(504);
        assertThat(error.getCode()).isEqualTo("GATEWAY_UPSTREAM_TIMEOUT");
        assertThat(error.getMessage()).contains("Upstream service timed out waiting for response from: core");
        assertThat(error.getMessage()).doesNotContain("127.0.0.1"); // No internal IPs leaked
    }

    @Test
    @DisplayName("AC-10 / AC-11: Auth endpoint enforces 64 KB limit and returns HTTP 413 Payload Too Large")
    void testAuthEndpointPayloadSizeLimitEnforcement() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        byte[] oversizedPayload = new byte[70_000]; // Exceeds 64 KB auth limit

        ResponseEntity<?> response = dispatcherController.dispatch(request, HttpMethod.POST, new HttpHeaders(), oversizedPayload);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        GatewayErrorResponse error = (GatewayErrorResponse) response.getBody();
        assertThat(error).isNotNull();
        assertThat(error.getCode()).isEqualTo("PAYLOAD_TOO_LARGE");
        assertThat(error.getMessage()).contains("Request payload exceeds allowed limit of 65536 bytes");
        verifyNoInteractions(forwardingService);
    }

    @Test
    @DisplayName("AC-18: Dynamic Job Form and Application endpoints support payloads up to 5 MB")
    void testDynamicJobFormLargePayloadSupported() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/jobs");
        byte[] validLargeFormPayload = new byte[2_000_000]; // 2 MB (within 5 MB form limit)

        doReturn(ResponseEntity.ok("{\"created\":true}"))
                .when(forwardingService).forward(any(), any(), any(), any(), any(), any(), any());

        // Token mock for auth-required route
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("valid-test-token");
        when(jwtValidator.extractBearerToken(any())).thenReturn("valid-test-token");
        when(jwtValidator.validateToken("valid-test-token")).thenReturn(
                GatewayJwtValidationResult.valid(GatewayUserPrincipal.builder().userId(10L).role("ROLE_USER").build())
        );

        ResponseEntity<?> response = dispatcherController.dispatch(request, HttpMethod.POST, headers, validLargeFormPayload);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(forwardingService, times(1)).forward(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("AC-11: File upload routes support up to 10 MB while rejecting payloads > 10 MB")
    void testFileUploadRoutes10MbLimit() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/profile");
        byte[] oversizedResume = new byte[11_000_000]; // 11 MB (exceeds 10 MB)

        ResponseEntity<?> response = dispatcherController.dispatch(request, HttpMethod.POST, new HttpHeaders(), oversizedResume);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        GatewayErrorResponse error = (GatewayErrorResponse) response.getBody();
        assertThat(error).isNotNull();
        assertThat(error.getMessage()).contains("limit of 10485760 bytes");
    }

    @Test
    @DisplayName("AC-12: Excessively long URI targets return HTTP 414 URI Too Long")
    void testUriTooLongRejected() {
        String longPath = "/api/users/" + "a".repeat(2500);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", longPath);

        ResponseEntity<?> response = dispatcherController.dispatch(request, HttpMethod.GET, new HttpHeaders(), new byte[0]);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.URI_TOO_LONG);
        GatewayErrorResponse error = (GatewayErrorResponse) response.getBody();
        assertThat(error).isNotNull();
        assertThat(error.getCode()).isEqualTo("URI_TOO_LONG");
    }

    @Test
    @DisplayName("AC-12: Oversized headers return HTTP 431 Request Header Fields Too Large")
    void testOversizedHeadersRejected() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/users/profile");
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Oversized-Header", "X".repeat(20_000)); // 20 KB (exceeds 16 KB)

        ResponseEntity<?> response = dispatcherController.dispatch(request, HttpMethod.GET, headers, new byte[0]);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.valueOf(431));
        GatewayErrorResponse error = (GatewayErrorResponse) response.getBody();
        assertThat(error).isNotNull();
        assertThat(error.getCode()).isEqualTo("HEADERS_TOO_LARGE");
    }

    @Test
    @DisplayName("AC-14 / AC-15: Outbound concurrency limits reject excess requests with HTTP 503 and Retry-After")
    void testOutboundConcurrencyBulkheadRejection() {
        GatewayProperties tightProps = new GatewayProperties();
        tightProps.getConcurrency().setMaxConcurrentRequestsPerTarget(2);
        tightProps.getConcurrency().setAcquisitionTimeoutMs(50); // fast timeout for test

        GatewayConcurrencyManager tightManager = new GatewayConcurrencyManager(tightProps, null);
        GatewayDispatcherController tightController = new GatewayDispatcherController(
                routeRegistry,
                forwardingService,
                tightProps,
                jwtValidator,
                null,
                policyResolver,
                tightManager
        );

        // Acquire permits to saturate target "core"
        var p1 = tightManager.acquirePermit("core");
        var p2 = tightManager.acquirePermit("core");

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        ResponseEntity<?> response = tightController.dispatch(request, HttpMethod.POST, new HttpHeaders(), new byte[0]);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("2");
        GatewayErrorResponse error = (GatewayErrorResponse) response.getBody();
        assertThat(error).isNotNull();
        assertThat(error.getCode()).isEqualTo("GATEWAY_CAPACITY_EXHAUSTED");

        // Release permit and verify next request succeeds
        p1.close();
        doReturn(ResponseEntity.ok("{\"ok\":true}"))
                .when(forwardingService).forward(any(), any(), any(), any(), any(), any(), any());

        ResponseEntity<?> retryResponse = tightController.dispatch(request, HttpMethod.POST, new HttpHeaders(), new byte[0]);
        assertThat(retryResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        p2.close();
    }
}

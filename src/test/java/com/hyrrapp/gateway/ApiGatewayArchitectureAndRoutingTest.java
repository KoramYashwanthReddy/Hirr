package com.hyrrapp.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalRestClientFactory;
import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.config.CorrelationContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 09 Specification Tests: API Gateway Architecture, Header Sanitization,
 * Route Registry and Resolution, Forwarding Safety, Error Normalization, and Health Reporting.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 09: API Gateway and External API Entry Point Test")
public class ApiGatewayArchitectureAndRoutingTest {

    @Autowired
    private GatewayProperties properties;

    @Autowired
    private GatewayRouteRegistry routeRegistry;

    @Autowired
    private GatewayHealthIndicator healthIndicator;

    @Autowired
    private GatewayRouteController routeController;

    @Autowired
    private GatewayHeaderSanitizationFilter sanitizationFilter;

    @Autowired
    private GatewayForwardingService forwardingService;

    @Autowired
    private InternalServiceProperties internalServiceProperties;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(routeController)
                .addFilters(sanitizationFilter)
                .build();
    }

    @AfterEach
    void tearDown() {
        CorrelationContext.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("1. Gateway Configuration and Properties")
    class GatewayConfigurationTests {

        @Test
        @DisplayName("Gateway properties default values are correctly populated")
        void testDefaultProperties() {
            assertThat(properties.isEnabled()).isTrue();
            assertThat(properties.getPublicApiPrefix()).isEqualTo("/api");
            assertThat(properties.isStripUntrustedHeaders()).isTrue();
            assertThat(properties.getDefaultConnectTimeoutMs()).isEqualTo(3000);
            assertThat(properties.getDefaultReadTimeoutMs()).isEqualTo(5000);
            assertThat(properties.getCors()).isNotNull();
            assertThat(properties.getCors().getAllowedOrigins()).contains("http://localhost:3000");
            assertThat(properties.getCors().getAllowedMethods()).contains("GET", "POST", "PUT", "DELETE");
            assertThat(properties.getCors().isAllowCredentials()).isTrue();
        }

        @Test
        @DisplayName("Gateway route definition supports custom builder and properties")
        void testRouteDefinitionBuilder() {
            GatewayRouteDefinition customRoute = GatewayRouteDefinition.builder()
                    .id("custom-analytics")
                    .pathPattern("/api/v1/analytics/**")
                    .target("http://hirrapp-analytics:8080")
                    .authRequired(true)
                    .rolesAllowed(List.of("ADMIN"))
                    .rateLimitTier("api")
                    .timeoutMs(4000)
                    .enabled(true)
                    .build();

            assertThat(customRoute.getId()).isEqualTo("custom-analytics");
            assertThat(customRoute.getTarget()).isEqualTo("http://hirrapp-analytics:8080");
            assertThat(customRoute.getTimeoutMs()).isEqualTo(4000);
            assertThat(customRoute.isAuthRequired()).isTrue();
        }
    }

    @Nested
    @DisplayName("2. Header Sanitization and Public Ingress Security")
    class HeaderSanitizationTests {

        @Test
        @DisplayName("Untrusted internal service key and forged tenant ID are stripped from public API requests")
        void testUntrustedHeadersStripped() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/jobs");
            request.addHeader("X-Internal-Service-Key", "forged-secret-key");
            request.addHeader("X-Tenant-ID", "tenant-spoofed-123");
            request.addHeader("X-Caller-Service", "evil-external-client");
            request.addHeader("Authorization", "Bearer valid.jwt.token");
            request.addHeader("Content-Type", "application/json");

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain() {
                @Override
                public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                    HttpServletRequest httpReq = (HttpServletRequest) req;
                    // Verify untrusted headers are completely stripped
                    assertThat(httpReq.getHeader("X-Internal-Service-Key")).isNull();
                    assertThat(httpReq.getHeader("X-Tenant-ID")).isNull();
                    assertThat(httpReq.getHeader("X-Caller-Service")).isNull();

                    // Verify legitimate headers remain intact
                    assertThat(httpReq.getHeader("Authorization")).isEqualTo("Bearer valid.jwt.token");
                    assertThat(httpReq.getHeader("Content-Type")).isEqualTo("application/json");
                }
            };

            sanitizationFilter.doFilter(request, response, filterChain);
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        }

        @Test
        @DisplayName("Header values with CRLF control characters are sanitized against response splitting")
        void testCrlfInjectionSanitized() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/candidates");
            request.addHeader("X-Custom-Client", "safe-value\r\nInjected-Header: evil");
            request.addHeader("Authorization", "Bearer token-123");

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain() {
                @Override
                public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                    HttpServletRequest httpReq = (HttpServletRequest) req;
                    String sanitized = httpReq.getHeader("X-Custom-Client");
                    assertThat(sanitized).isNotNull();
                    assertThat(sanitized).doesNotContain("\r");
                    assertThat(sanitized).doesNotContain("\n");
                    assertThat(sanitized).isEqualTo("safe-valueInjected-Header: evil");
                }
            };

            sanitizationFilter.doFilter(request, response, filterChain);
        }

        @Test
        @DisplayName("Direct external ingress to internal endpoints is blocked when blockDirectInternalAccess is enabled")
        void testBlockDirectInternalAccess() throws ServletException, IOException {
            GatewayProperties customProps = new GatewayProperties();
            customProps.setBlockDirectInternalAccess(true);
            GatewayHeaderSanitizationFilter strictFilter = new GatewayHeaderSanitizationFilter(customProps, objectMapper);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/v1/ping");
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            strictFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
            assertThat(response.getContentType()).contains(MediaType.APPLICATION_JSON_VALUE);
            assertThat(response.getContentAsString()).contains("FORBIDDEN_INTERNAL_ROUTE");
        }
    }

    @Nested
    @DisplayName("3. Gateway Route Registry and Matching")
    class RouteRegistryTests {

        @Test
        @DisplayName("Default route registry contains all expected business domains")
        void testDefaultRoutesRegistered() {
            List<GatewayRouteDefinition> allRoutes = routeRegistry.getAllRoutes();
            assertThat(allRoutes).isNotEmpty();

            List<String> routeIds = allRoutes.stream().map(GatewayRouteDefinition::getId).toList();
            assertThat(routeIds).contains(
                    "auth", "users", "profile", "company", "jobs",
                    "applications", "interviews", "recommendations-v1",
                    "billing", "subscription", "superadmin", "internal"
            );
        }

        @Test
        @DisplayName("Route matcher correctly maps incoming paths to authoritative route definitions")
        void testPathMatching() {
            Optional<GatewayRouteDefinition> authMatch = routeRegistry.matchRoute("/api/auth/login");
            assertThat(authMatch).isPresent();
            assertThat(authMatch.get().getId()).isEqualTo("auth");
            assertThat(authMatch.get().getTarget()).isEqualTo("local");
            assertThat(authMatch.get().isAuthRequired()).isFalse();

            Optional<GatewayRouteDefinition> jobsMatch = routeRegistry.matchRoute("/api/jobs/123");
            assertThat(jobsMatch).isPresent();
            assertThat(jobsMatch.get().getId()).isEqualTo("jobs");
            assertThat(jobsMatch.get().isAuthRequired()).isFalse();

            Optional<GatewayRouteDefinition> applicationsMatch = routeRegistry.matchRoute("/api/applications/123");
            assertThat(applicationsMatch).isPresent();
            assertThat(applicationsMatch.get().isAuthRequired()).isTrue();

            Optional<GatewayRouteDefinition> recoMatch = routeRegistry.matchRoute("/api/v1/recommendations/matches");
            assertThat(recoMatch).isPresent();
            assertThat(recoMatch.get().getId()).isEqualTo("recommendations-v1");

            Optional<GatewayRouteDefinition> unknownMatch = routeRegistry.matchRoute("/api/unknown-domain/xyz");
            assertThat(unknownMatch).isEmpty();
        }

        @Test
        @DisplayName("Dynamic route registration allows registering new or extracted routes")
        void testDynamicRouteRegistration() {
            GatewayRouteDefinition newRoute = GatewayRouteDefinition.builder()
                    .id("tenant-provisioning")
                    .pathPattern("/api/v1/provisioning/**")
                    .target("local")
                    .authRequired(true)
                    .build();

            routeRegistry.registerRoute("tenant-provisioning", newRoute);

            Optional<GatewayRouteDefinition> retrieved = routeRegistry.findRoute("tenant-provisioning");
            assertThat(retrieved).isPresent();
            assertThat(retrieved.get().getPathPattern()).isEqualTo("/api/v1/provisioning/**");

            Optional<GatewayRouteDefinition> matched = routeRegistry.matchRoute("/api/v1/provisioning/create");
            assertThat(matched).isPresent();
            assertThat(matched.get().getId()).isEqualTo("tenant-provisioning");
        }
    }

    @Nested
    @DisplayName("4. Gateway Forwarding and Downstream Resilience")
    class ForwardingResilienceTests {

        @Test
        @DisplayName("Forwarding service rejects local routes from being forwarded via remote HTTP client")
        void testLocalRouteThrowsException() {
            GatewayRouteDefinition localRoute = GatewayRouteDefinition.builder()
                    .id("jobs")
                    .pathPattern("/api/jobs/**")
                    .target("local")
                    .build();

            assertThatThrownBy(() -> forwardingService.forward(localRoute, org.springframework.http.HttpMethod.GET, "/api/jobs", null, null, "127.0.0.1"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Cannot forward local route via HTTP proxy");
        }

        @Test
        @DisplayName("Downstream error response normalizes safely without leaking internal details")
        void testDownstreamErrorNormalization() {
            GatewayErrorResponse error = GatewayErrorResponse.builder()
                    .timestamp(java.time.Instant.now())
                    .status(HttpStatus.BAD_GATEWAY.value())
                    .code("BAD_GATEWAY")
                    .message("Unable to communicate with downstream service")
                    .path("/api/v1/billing/invoices")
                    .correlationId("corr-test-1234")
                    .build();

            assertThat(error.getStatus()).isEqualTo(502);
            assertThat(error.getCode()).isEqualTo("BAD_GATEWAY");
            assertThat(error.getCorrelationId()).isEqualTo("corr-test-1234");
            assertThat(error.getMessage()).doesNotContain("Exception");
            assertThat(error.getMessage()).doesNotContain("jdbc:");
        }
    }

    @Nested
    @DisplayName("5. Gateway Diagnostics, Health, and Operational Endpoints")
    class DiagnosticsAndHealthTests {

        @Test
        @DisplayName("Gateway info endpoint returns public metadata and active configuration")
        void testGatewayInfoEndpoint() throws Exception {
            mockMvc.perform(get("/api/v1/gateway/info"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.service").value("HirrApp API Gateway"))
                    .andExpect(jsonPath("$.version").value("v1.0.0"))
                    .andExpect(jsonPath("$.architecture").value("Transitional In-App Gateway Router"))
                    .andExpect(jsonPath("$.headerSanitizationActive").value(true));
        }

        @Test
        @DisplayName("Gateway routes endpoint returns complete route matrix when invoked by ADMIN")
        void testGatewayRoutesEndpoint() throws Exception {
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            "admin@hyrrapp.com", "N/A",
                            java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))
                    )
            );

            mockMvc.perform(get("/api/v1/gateway/routes"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("SUCCESS"))
                    .andExpect(jsonPath("$.total").isNumber())
                    .andExpect(jsonPath("$.routes").isArray());
        }

        @Test
        @DisplayName("Gateway health indicator reports operational status and route counts")
        void testGatewayHealthIndicator() {
            Health health = healthIndicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            Map<String, Object> details = health.getDetails();
            assertThat(details.get("gatewayMode")).isEqualTo("TRANSITIONAL_EMBEDDED_GATEWAY");
            assertThat(details.get("headerSanitization")).isEqualTo("ACTIVE");
            assertThat((Long) details.get("totalRoutes")).isGreaterThan(0);
        }
    }
}

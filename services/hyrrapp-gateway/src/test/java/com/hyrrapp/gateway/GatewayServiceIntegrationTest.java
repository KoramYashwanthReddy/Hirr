package com.hyrrapp.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = GatewayServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("HirrApp Gateway Service: Architecture, Route Resolution, and Security Tests")
class GatewayServiceIntegrationTest {

    @Autowired
    private GatewayProperties properties;

    @Autowired
    private GatewayRouteRegistry routeRegistry;

    @Autowired
    private GatewayHealthIndicator healthIndicator;

    @Autowired
    private GatewayHeaderSanitizationFilter sanitizationFilter;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(sanitizationFilter)
                .build();
    }

    @Test
    @DisplayName("Gateway properties and default configurations are active")
    void testGatewayProperties() {
        assertThat(properties.isEnabled()).isTrue();
        assertThat(properties.getPublicApiPrefix()).isEqualTo("/api");
        assertThat(properties.isStripUntrustedHeaders()).isTrue();
        assertThat(properties.getDefaultConnectTimeoutMs()).isEqualTo(3000);
    }

    @Test
    @DisplayName("Route registry resolves downstream microservice destinations correctly")
    void testRouteResolution() {
        // Notification route
        var notifRoute = routeRegistry.matchRoute("/api/v1/notifications");
        assertThat(notifRoute).isPresent();
        assertThat(notifRoute.get().getTarget()).isEqualTo("notification");

        // Billing route
        var billingRoute = routeRegistry.matchRoute("/api/v1/billing/plans");
        assertThat(billingRoute).isPresent();
        assertThat(billingRoute.get().getTarget()).isEqualTo("core");

        // Core jobs route
        var jobsRoute = routeRegistry.matchRoute("/api/v1/jobs");
        assertThat(jobsRoute).isPresent();
        assertThat(jobsRoute.get().getTarget()).isEqualTo("core");
    }

    @Test
    @DisplayName("Header sanitization filter strips spoofed internal headers from public requests")
    void testHeaderSanitization() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");
        request.addHeader("X-Internal-Service-Key", "forged-secret-key");
        request.addHeader("X-Tenant-ID", "999");
        request.addHeader("X-Caller-Service", "attacker-service");
        request.addHeader("Authorization", "Bearer legitimate-token");

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        sanitizationFilter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        jakarta.servlet.http.HttpServletRequest filteredRequest = (jakarta.servlet.http.HttpServletRequest) chain.getRequest();
        assertThat(filteredRequest.getHeader("X-Internal-Service-Key")).isNull();
        assertThat(filteredRequest.getHeader("X-Tenant-ID")).isNull();
        assertThat(filteredRequest.getHeader("X-Caller-Service")).isNull();
        assertThat(filteredRequest.getHeader("Authorization")).isEqualTo("Bearer legitimate-token");
    }

    @Test
    @DisplayName("Gateway health indicator reports operational status and route counts")
    void testGatewayHealth() {
        Health health = healthIndicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsKey("totalRoutes");
        assertThat(health.getDetails()).containsKey("remoteRoutes");
        assertThat(health.getDetails().get("headerSanitization")).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("Gateway blocks direct external access to internal endpoints with HTTP 403")
    void testDirectInternalAccessBlocked() throws Exception {
        mockMvc.perform(get("/internal/billing/entitlements/123")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_INTERNAL_ROUTE"));
    }

    private String generateTestToken(String subject, String role) {
        byte[] keyBytes = "your_jwt_secret_key_minimum_256_bits_for_hmac_sha_test".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return io.jsonwebtoken.Jwts.builder()
                .subject(subject)
                .claim("role", role)
                .claim("userId", 101L)
                .issuedAt(new java.util.Date())
                .expiration(new java.util.Date(System.currentTimeMillis() + 3600000))
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(keyBytes))
                .compact();
    }

    @Test
    @DisplayName("Gateway returns 502 Bad Gateway gracefully when downstream target service is unreachable")
    void testUnreachableDownstreamReturnsBadGateway() throws Exception {
        String token = generateTestToken("test@hyrrapp.com", "USER");
        mockMvc.perform(get("/api/v1/billing/plans")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(502, 503))
                .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.isOneOf("GATEWAY_ROUTING_FAILURE", "CIRCUIT_BREAKER_OPEN")));
    }
}

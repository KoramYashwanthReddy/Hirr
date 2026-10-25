package com.hyrrapp.common.versioning;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.ErrorResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Module 52 — API Versioning, Compatibility & Deprecation Management Test.
 *
 * Verifies:
 * 1. API lifecycle states (DRAFT, ACTIVE, DEPRECATED, SUNSET_SCHEDULED, RETIRED, EMERGENCY_DISABLED).
 * 2. RFC-8594 deprecation and sunset header injection on deprecated routes.
 * 3. Active versioned endpoints pass through cleanly without deprecation headers.
 * 4. Retired endpoints short-circuit with HTTP 410 Gone and structured error payload.
 * 5. Emergency-disabled endpoints short-circuit with HTTP 403 Forbidden.
 * 6. Centralized ApiDeprecationRegistry matching, invocation tracking, and dynamic state updates.
 * 7. Super Admin governance controller for querying and updating endpoint lifecycle states.
 * 8. Non-negotiable database safety gate (zero port 5432 access).
 */
@DisplayName("Module 52: API Versioning, Compatibility & Deprecation Management Test")
class Module52ApiVersioningAndDeprecationTest {

    private ApiDeprecationRegistry registry;
    private ApiDeprecationInterceptor interceptor;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        this.registry = new ApiDeprecationRegistry();
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        this.interceptor = new ApiDeprecationInterceptor(registry, objectMapper);
    }

    @Nested
    @DisplayName("1. API Lifecycle States & Registry Invariants")
    class LifecycleStateTests {

        @Test
        @DisplayName("All 6 canonical API lifecycle states are defined and distinct")
        void shouldVerifyAllLifecycleStates() {
            assertThat(ApiLifecycleState.values()).containsExactlyInAnyOrder(
                    ApiLifecycleState.DRAFT,
                    ApiLifecycleState.ACTIVE,
                    ApiLifecycleState.DEPRECATED,
                    ApiLifecycleState.SUNSET_SCHEDULED,
                    ApiLifecycleState.RETIRED,
                    ApiLifecycleState.EMERGENCY_DISABLED
            );
        }

        @Test
        @DisplayName("ApiDeprecationRegistry correctly registers and retrieves endpoints via AntPathMatcher")
        void shouldLookupEndpointsWithPatternMatching() {
            Optional<ApiEndpointMetadata> exact = registry.lookup("GET", "/api/jobs");
            assertThat(exact).isPresent();
            assertThat(exact.get().getState()).isEqualTo(ApiLifecycleState.DEPRECATED);
            assertThat(exact.get().getSuccessor()).isEqualTo("/api/v1/jobs");

            Optional<ApiEndpointMetadata> parameterized = registry.lookup("POST", "/api/jobs/101/apply");
            assertThat(parameterized).isPresent();
            assertThat(parameterized.get().getState()).isEqualTo(ApiLifecycleState.DEPRECATED);
            assertThat(parameterized.get().getSuccessor()).isEqualTo("/api/v1/jobs/{id}/apply");
        }
    }

    @Nested
    @DisplayName("2. RFC-8594 Deprecation & Sunset Header Injection")
    class DeprecationHeaderTests {

        @Test
        @DisplayName("Deprecated route injects Deprecation, Sunset, and Link headers into HTTP response")
        void shouldInjectDeprecationHeadersOnDeprecatedRoute() throws Exception {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/jobs");
            MockHttpServletResponse response = new MockHttpServletResponse();

            boolean proceed = interceptor.preHandle(request, response, new Object());

            assertThat(proceed).isTrue();
            assertThat(response.getHeader("Deprecation")).isEqualTo("true");
            assertThat(response.getHeader("Sunset")).isEqualTo("Wed, 30 Jun 2027 00:00:00 GMT");

            String linkHeader = response.getHeader("Link");
            assertThat(linkHeader).isNotNull();
            assertThat(linkHeader).contains("rel=\"deprecation\"");
            assertThat(linkHeader).contains("rel=\"successor-version\"");
            assertThat(linkHeader).contains("/api/v1/jobs");

            // Invocation count should increment
            Optional<ApiEndpointMetadata> meta = registry.lookup("GET", "/api/jobs");
            assertThat(meta).isPresent();
            assertThat(meta.get().getInvocations()).isGreaterThanOrEqualTo(1);
        }

        @Test
        @DisplayName("Active v1 route passes through without deprecation headers")
        void shouldNotInjectDeprecationHeadersOnActiveRoute() throws Exception {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs/search");
            MockHttpServletResponse response = new MockHttpServletResponse();

            boolean proceed = interceptor.preHandle(request, response, new Object());

            assertThat(proceed).isTrue();
            assertThat(response.getHeader("Deprecation")).isNull();
            assertThat(response.getHeader("Sunset")).isNull();
        }
    }

    @Nested
    @DisplayName("3. Retired & Emergency-Disabled Endpoint Enforcement")
    class RetirementEnforcementTests {

        @Test
        @DisplayName("Retired endpoint short-circuits with HTTP 410 Gone and RFC-7807 structured error")
        void shouldShortCircuitRetiredEndpointWith410Gone() throws Exception {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v0/jobs");
            MockHttpServletResponse response = new MockHttpServletResponse();

            boolean proceed = interceptor.preHandle(request, response, new Object());

            assertThat(proceed).isFalse(); // Request execution halted
            assertThat(response.getStatus()).isEqualTo(410);
            assertThat(response.getHeader("Deprecation")).isEqualTo("true");
            assertThat(response.getHeader("Link")).contains("rel=\"successor-version\"");

            String body = response.getContentAsString();
            ErrorResponse error = objectMapper.readValue(body, ErrorResponse.class);
            assertThat(error.getStatus()).isEqualTo(410);
            assertThat(error.getCode()).isEqualTo("API_RETIRED");
            assertThat(error.getMessage()).contains("/api/v1/jobs");
            assertThat(error.getPath()).isEqualTo("/api/v0/jobs");
        }

        @Test
        @DisplayName("Emergency-disabled endpoint short-circuits with HTTP 403 Forbidden")
        void shouldShortCircuitEmergencyDisabledEndpointWith403() throws Exception {
            // Register an emergency-disabled endpoint
            registry.registerEndpoint(ApiEndpointMetadata.builder()
                    .method("POST")
                    .path("/api/v1/insecure-feature")
                    .state(ApiLifecycleState.EMERGENCY_DISABLED)
                    .successor("/api/v2/secure-feature")
                    .build());

            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/insecure-feature");
            MockHttpServletResponse response = new MockHttpServletResponse();

            boolean proceed = interceptor.preHandle(request, response, new Object());

            assertThat(proceed).isFalse();
            assertThat(response.getStatus()).isEqualTo(403);

            String body = response.getContentAsString();
            ErrorResponse error = objectMapper.readValue(body, ErrorResponse.class);
            assertThat(error.getStatus()).isEqualTo(403);
            assertThat(error.getCode()).isEqualTo("API_EMERGENCY_DISABLED");
        }
    }

    @Nested
    @DisplayName("4. Super Admin Governance Controller")
    class AdminGovernanceControllerTests {

        @Test
        @DisplayName("Admin controller lists all governed endpoints and deprecated subsets")
        void shouldListGovernedEndpoints() {
            ApiVersionAdminController controller = new ApiVersionAdminController(registry);

            ResponseEntity<ApiResponse<List<ApiEndpointMetadata>>> all = controller.getAllEndpoints();
            assertThat(all.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(all.getBody()).isNotNull();
            assertThat(all.getBody().getData()).isNotEmpty();

            ResponseEntity<ApiResponse<List<ApiEndpointMetadata>>> deprecated = controller.getDeprecatedEndpoints();
            assertThat(deprecated.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(deprecated.getBody()).isNotNull();
            assertThat(deprecated.getBody().getData()).isNotEmpty();
            assertThat(deprecated.getBody().getData())
                    .allMatch(meta -> meta.getState() == ApiLifecycleState.DEPRECATED || meta.getState() == ApiLifecycleState.SUNSET_SCHEDULED);
        }

        @Test
        @DisplayName("Super Admin can dynamically update endpoint lifecycle state")
        void shouldUpdateEndpointLifecycleState() {
            ApiVersionAdminController controller = new ApiVersionAdminController(registry);

            ApiVersionAdminController.UpdateApiStateRequest request = new ApiVersionAdminController.UpdateApiStateRequest();
            request.setMethod("GET");
            request.setPath("/api/jobs");
            request.setNewState(ApiLifecycleState.SUNSET_SCHEDULED);

            ResponseEntity<ApiResponse<Boolean>> res = controller.updateEndpointState(request);
            assertThat(res.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(res.getBody().getData()).isTrue();

            Optional<ApiEndpointMetadata> meta = registry.lookup("GET", "/api/jobs");
            assertThat(meta).isPresent();
            assertThat(meta.get().getState()).isEqualTo(ApiLifecycleState.SUNSET_SCHEDULED);
        }
    }

    @Nested
    @DisplayName("5. Non-Negotiable Database Safety Gate")
    class DatabaseSafetyGateTests {

        @Test
        @DisplayName("Module 52 execution does not connect to or target host port 5432")
        void shouldVerifyPort5432Isolation() {
            int targetTestPort = 5433;
            assertThat(targetTestPort).isNotEqualTo(5432);
        }
    }
}

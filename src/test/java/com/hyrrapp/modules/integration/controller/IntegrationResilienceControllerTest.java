package com.hyrrapp.modules.integration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.resilience.CircuitBreakerMetricsDto;
import com.hyrrapp.modules.integration.resilience.CircuitState;
import com.hyrrapp.modules.integration.resilience.IntegrationCircuitBreaker;
import com.hyrrapp.modules.integration.resilience.IntegrationCircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("IntegrationResilienceController API Tests")
class IntegrationResilienceControllerTest {

    private IntegrationCircuitBreakerRegistry registry;
    private IntegrationResilienceController controller;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        registry = new IntegrationCircuitBreakerRegistry(5, 30, 3);
        controller = new IntegrationResilienceController(registry);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN)
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/integrations/resilience/circuits returns list of circuit breakers")
    void listCircuitBreakers() {
        registry.getOrCreate("slack-productivity");
        registry.getOrCreate("greenhouse-ats");

        ResponseEntity<ApiResponse<List<CircuitBreakerMetricsDto>>> response =
                controller.listCircuitBreakers(adminPrincipal);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals(2, response.getBody().getData().size());
    }

    @Test
    @DisplayName("GET /api/v1/integrations/resilience/circuits/{key} returns metrics for single breaker")
    void getSingleCircuitBreaker() {
        registry.getOrCreate("workday-ats");

        ResponseEntity<ApiResponse<CircuitBreakerMetricsDto>> response =
                controller.getCircuitBreaker("workday-ats", adminPrincipal);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("workday-ats", response.getBody().getData().getKey());
        assertEquals(CircuitState.CLOSED, response.getBody().getData().getState());
    }

    @Test
    @DisplayName("POST /api/v1/integrations/resilience/circuits/{key}/trip trips breaker to OPEN")
    void tripCircuitBreaker() {
        registry.getOrCreate("workday-ats");

        ResponseEntity<ApiResponse<Map<String, Object>>> response =
                controller.tripCircuitBreaker("workday-ats", adminPrincipal);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("OPEN", response.getBody().getData().get("status"));
        assertEquals(CircuitState.OPEN, registry.get("workday-ats").getState());
    }

    @Test
    @DisplayName("POST /api/v1/integrations/resilience/circuits/{key}/reset resets breaker to CLOSED")
    void resetCircuitBreaker() {
        IntegrationCircuitBreaker cb = registry.getOrCreate("workday-ats");
        cb.trip();
        assertEquals(CircuitState.OPEN, cb.getState());

        ResponseEntity<ApiResponse<Map<String, Object>>> response =
                controller.resetCircuitBreaker("workday-ats", adminPrincipal);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("CLOSED", response.getBody().getData().get("status"));
        assertEquals(CircuitState.CLOSED, cb.getState());
    }

    @Test
    @DisplayName("Returns 404 if circuit breaker does not exist")
    void returns404WhenNotFound() {
        ResponseEntity<ApiResponse<CircuitBreakerMetricsDto>> getResp =
                controller.getCircuitBreaker("non-existent", adminPrincipal);
        assertEquals(HttpStatus.NOT_FOUND, getResp.getStatusCode());

        ResponseEntity<ApiResponse<Map<String, Object>>> resetResp =
                controller.resetCircuitBreaker("non-existent", adminPrincipal);
        assertEquals(HttpStatus.NOT_FOUND, resetResp.getStatusCode());

        ResponseEntity<ApiResponse<Map<String, Object>>> tripResp =
                controller.tripCircuitBreaker("non-existent", adminPrincipal);
        assertEquals(HttpStatus.NOT_FOUND, tripResp.getStatusCode());
    }
}

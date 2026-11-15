package com.hyrrapp.modules.support.gateway.controller;

import com.hyrrapp.modules.support.gateway.dto.*;
import com.hyrrapp.modules.support.gateway.service.GatewayGovernanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class GatewayGovernanceControllerTest {

    @Mock
    private GatewayGovernanceService gatewayGovernanceService;

    @InjectMocks
    private GatewayGovernanceController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/gateway/summary returns 200 with summary payload")
    void testGetSummary() throws Exception {
        GatewaySummaryDto summary = GatewaySummaryDto.builder()
                .gatewayModel("IN_APPLICATION_MODULAR_MONOLITH_GATEWAY")
                .rationale("Modular monolith entry point")
                .publicApiPrefix("/api")
                .enforceTls(true)
                .stripUntrustedHeaders(true)
                .blockDirectInternalAccess(true)
                .totalRoutes(22)
                .authenticatedRoutes(16)
                .publicRoutes(6)
                .internalOnlyRoutes(1)
                .proxyRoutes(2)
                .rateLimitTiersCount(9)
                .routesByGroup(Map.of("SUPPORT_PLATFORM", 9))
                .build();

        when(gatewayGovernanceService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/gateway/summary")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gatewayModel").value("IN_APPLICATION_MODULAR_MONOLITH_GATEWAY"))
                .andExpect(jsonPath("$.totalRoutes").value(22))
                .andExpect(jsonPath("$.stripUntrustedHeaders").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/support/gateway/routes returns 200 with route list")
    void testGetAllRoutes() throws Exception {
        GatewayRouteDto route = GatewayRouteDto.builder()
                .id("SUPPORT-GATEWAY")
                .name("API Gateway & Request Routing Governance")
                .pathPattern("/api/v1/support/gateway/**")
                .routeGroup("SUPPORT_PLATFORM")
                .targetType("LOCAL_IN_PROCESS")
                .targetDestination("com.hyrrapp.modules.support.gateway")
                .authRequired(true)
                .allowedRoles(List.of("ADMIN", "SUPER_ADMIN"))
                .allowedMethods(List.of("GET", "POST"))
                .rateLimitTier("ADMIN_DIAGNOSTICS")
                .rateLimitRps(30)
                .timeoutMs(3000)
                .internalOnly(false)
                .enabled(true)
                .description("Module 9 gateway route")
                .build();

        when(gatewayGovernanceService.getAllRoutes()).thenReturn(List.of(route));

        mockMvc.perform(get("/api/v1/support/gateway/routes")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("SUPPORT-GATEWAY"))
                .andExpect(jsonPath("$[0].pathPattern").value("/api/v1/support/gateway/**"));
    }

    @Test
    @DisplayName("GET /api/v1/support/gateway/routes/{id} returns 200 when found or 404 when absent")
    void testGetRouteById() throws Exception {
        GatewayRouteDto route = GatewayRouteDto.builder()
                .id("AUTH-PUBLIC")
                .name("Authentication")
                .pathPattern("/api/auth/**")
                .build();

        when(gatewayGovernanceService.getRouteById("AUTH-PUBLIC")).thenReturn(Optional.of(route));
        when(gatewayGovernanceService.getRouteById("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/gateway/routes/AUTH-PUBLIC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("AUTH-PUBLIC"));

        mockMvc.perform(get("/api/v1/support/gateway/routes/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/gateway/validate returns 200 with validation report")
    void testValidateGatewayGovernance() throws Exception {
        GatewayRouteValidationReportDto report = GatewayRouteValidationReportDto.builder()
                .valid(true)
                .totalRoutesChecked(22)
                .passedChecks(22)
                .warningCount(0)
                .errorCount(0)
                .errorMessages(List.of())
                .warningMessages(List.of())
                .verifiedSafeguards(List.of("In-Application Gateway baseline verified"))
                .build();

        when(gatewayGovernanceService.validateGatewayGovernance()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/gateway/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalRoutesChecked").value(22));
    }

    @Test
    @DisplayName("GET /api/v1/support/gateway/policies/rate-limiting returns 200 with rate tiers")
    void testGetRateLimitingPolicies() throws Exception {
        RateLimitingPolicyDto policy = RateLimitingPolicyDto.builder()
                .tierName("AUTH_STRICT")
                .requestsPerMinute(60)
                .burstCapacity(10)
                .keyStrategy("CLIENT_IP")
                .description("Strict brute force protection")
                .build();

        when(gatewayGovernanceService.getRateLimitingPolicies()).thenReturn(List.of(policy));

        mockMvc.perform(get("/api/v1/support/gateway/policies/rate-limiting"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tierName").value("AUTH_STRICT"))
                .andExpect(jsonPath("$[0].requestsPerMinute").value(60));
    }
}

package com.hyrrapp.modules.support.authorization;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.authorization.controller.SupportAuthorizationController;
import com.hyrrapp.modules.support.authorization.dto.*;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SupportAuthorizationControllerTest {

    @Mock
    private SupportAuthorizationService authorizationService;

    @InjectMocks
    private SupportAuthorizationController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/authorization/summary returns 200 OK with summary metrics")
    void testGetSummary() throws Exception {
        SupportAuthorizationSummaryDto summary = SupportAuthorizationSummaryDto.builder()
                .totalPermissions(18)
                .totalMappedRoles(7)
                .totalRoleMappings(82)
                .supportedScopes(List.of("GLOBAL", "COMPANY", "TEAM"))
                .totalAccessDenialsLogged(2)
                .cacheStatus("ACTIVE_CONSISTENT")
                .defaultDecision("DENY_BY_DEFAULT")
                .registryVersion("1.0.0")
                .build();

        when(authorizationService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/authorization/summary")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPermissions").value(18))
                .andExpect(jsonPath("$.totalMappedRoles").value(7))
                .andExpect(jsonPath("$.defaultDecision").value("DENY_BY_DEFAULT"));
    }

    @Test
    @DisplayName("GET /api/v1/support/authorization/permissions returns 200 OK with registered permissions")
    void testGetPermissions() throws Exception {
        PermissionDto p1 = PermissionDto.builder()
                .permissionId("support.ticket.read")
                .domain("TICKET")
                .action("READ")
                .name("View Support Tickets")
                .sensitivity("STANDARD")
                .build();

        when(authorizationService.getRegisteredPermissions()).thenReturn(List.of(p1));

        mockMvc.perform(get("/api/v1/support/authorization/permissions")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].permissionId").value("support.ticket.read"))
                .andExpect(jsonPath("$[0].domain").value("TICKET"));
    }

    @Test
    @DisplayName("GET /api/v1/support/authorization/matrix returns 200 OK with role-to-permission mappings")
    void testGetRoleMatrix() throws Exception {
        RolePermissionMatrixDto m1 = RolePermissionMatrixDto.builder()
                .roleCode("SUPPORT_AGENT")
                .roleTitle("Tier 1 Support Agent")
                .permissions(List.of("support.dashboard.read", "support.ticket.read"))
                .build();

        when(authorizationService.getRolePermissionMatrix()).thenReturn(List.of(m1));

        mockMvc.perform(get("/api/v1/support/authorization/matrix")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roleCode").value("SUPPORT_AGENT"))
                .andExpect(jsonPath("$[0].permissions[0]").value("support.dashboard.read"));
    }

    @Test
    @DisplayName("POST /api/v1/support/authorization/simulate evaluates policy and returns decision")
    void testSimulatePolicy() throws Exception {
        AuthorizationSimulationRequest req = AuthorizationSimulationRequest.builder()
                .supportRole("SUPPORT_AGENT")
                .requestedPermission("support.ticket.read")
                .scopeType("GLOBAL")
                .build();

        AuthorizationSimulationResult res = AuthorizationSimulationResult.builder()
                .allowed(true)
                .decision("PERMITTED")
                .permissionId("support.ticket.read")
                .evaluatedRole("SUPPORT_AGENT")
                .evaluatedScopeType("GLOBAL")
                .reason("Authorization granted")
                .build();

        when(authorizationService.simulate(any(AuthorizationSimulationRequest.class))).thenReturn(res);

        mockMvc.perform(post("/api/v1/support/authorization/simulate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.decision").value("PERMITTED"))
                .andExpect(jsonPath("$.evaluatedRole").value("SUPPORT_AGENT"));
    }

    @Test
    @DisplayName("POST /api/v1/support/authorization/cache/evict flushes cache and returns 200 OK")
    void testCacheEvict() throws Exception {
        mockMvc.perform(post("/api/v1/support/authorization/cache/evict")
                        .param("userId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value("Evicted decision cache for user 101"));
    }
}


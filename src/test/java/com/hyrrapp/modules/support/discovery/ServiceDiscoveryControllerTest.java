package com.hyrrapp.modules.support.discovery;

import com.hyrrapp.modules.support.discovery.controller.ServiceDiscoveryController;
import com.hyrrapp.modules.support.discovery.dto.*;
import com.hyrrapp.modules.support.discovery.service.ServiceDiscoveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ServiceDiscoveryControllerTest {

    @Mock
    private ServiceDiscoveryService serviceDiscoveryService;

    @InjectMocks
    private ServiceDiscoveryController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/discovery/summary returns 200 and summary")
    void testGetSummary() throws Exception {
        ServiceDiscoverySummaryDto summary = ServiceDiscoverySummaryDto.builder()
                .selectedStrategy("DIRECT_CONFIG_AND_IN_PROCESS")
                .totalServices(8)
                .inProcessServices(6)
                .directConfigServices(2)
                .totalRelationships(5)
                .defaultConnectTimeoutMs(3000)
                .defaultReadTimeoutMs(5000)
                .discoveryHealthy(true)
                .build();

        when(serviceDiscoveryService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/discovery/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedStrategy").value("DIRECT_CONFIG_AND_IN_PROCESS"))
                .andExpect(jsonPath("$.totalServices").value(8))
                .andExpect(jsonPath("$.discoveryHealthy").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/support/discovery/services returns 200 and list")
    void testGetAllServices() throws Exception {
        ServiceDiscoveryNodeDto node = ServiceDiscoveryNodeDto.builder()
                .id("SVC-AUTH-IDENTITY")
                .name("Platform Authentication")
                .discoveryStrategy("IN_PROCESS_INTERFACE")
                .build();

        when(serviceDiscoveryService.getAllServices()).thenReturn(List.of(node));

        mockMvc.perform(get("/api/v1/support/discovery/services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("SVC-AUTH-IDENTITY"))
                .andExpect(jsonPath("$[0].discoveryStrategy").value("IN_PROCESS_INTERFACE"));
    }

    @Test
    @DisplayName("GET /api/v1/support/discovery/services/{id} returns 200 or 404")
    void testGetServiceById() throws Exception {
        ServiceDiscoveryNodeDto node = ServiceDiscoveryNodeDto.builder()
                .id("SVC-AUTH-IDENTITY")
                .name("Platform Authentication")
                .build();

        when(serviceDiscoveryService.getServiceById("SVC-AUTH-IDENTITY")).thenReturn(Optional.of(node));
        when(serviceDiscoveryService.getServiceById("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/discovery/services/SVC-AUTH-IDENTITY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("SVC-AUTH-IDENTITY"));

        mockMvc.perform(get("/api/v1/support/discovery/services/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/discovery/endpoints/{id} returns 200 or 404")
    void testResolveEndpoint() throws Exception {
        when(serviceDiscoveryService.resolveEndpoint("SVC-AUTH-IDENTITY")).thenReturn(Optional.of("in-process"));
        when(serviceDiscoveryService.resolveEndpoint("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/discovery/endpoints/SVC-AUTH-IDENTITY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceId").value("SVC-AUTH-IDENTITY"))
                .andExpect(jsonPath("$.resolvedEndpoint").value("in-process"));

        mockMvc.perform(get("/api/v1/support/discovery/endpoints/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/discovery/validate returns 200 and validation report")
    void testValidateDiscoveryGovernance() throws Exception {
        DiscoveryValidationReportDto report = DiscoveryValidationReportDto.builder()
                .valid(true)
                .totalServicesChecked(8)
                .totalRelationshipsChecked(5)
                .unknownServicesCount(0)
                .unauthenticatedRelationshipsCount(0)
                .invalidTimeoutCount(0)
                .arbitraryUrlVulnerabilitiesCount(0)
                .issues(Collections.emptyList())
                .build();

        when(serviceDiscoveryService.validateDiscoveryGovernance()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/discovery/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.unknownServicesCount").value(0));
    }
}


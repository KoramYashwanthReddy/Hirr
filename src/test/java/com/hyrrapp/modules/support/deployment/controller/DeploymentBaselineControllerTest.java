package com.hyrrapp.modules.support.deployment.controller;

import com.hyrrapp.modules.support.deployment.dto.*;
import com.hyrrapp.modules.support.deployment.service.DeploymentBaselineService;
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
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DeploymentBaselineControllerTest {

    @Mock
    private DeploymentBaselineService deploymentBaselineService;

    @InjectMocks
    private DeploymentBaselineController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/deployment/summary returns 200 with summary payload")
    void testGetSummary() throws Exception {
        DeploymentSummaryDto summary = DeploymentSummaryDto.builder()
                .selectedStrategy("CONTAINERIZED_MODULAR_MONOLITH_WITH_DOCKER_COMPOSE")
                .rationale("Modular monolith baseline")
                .totalDeployableUnits(2)
                .containerizedUnits(2)
                .totalBackingServices(2)
                .configuredEnvironments(4)
                .multiStageBuildEnabled(true)
                .nonRootExecutionEnforced(true)
                .gracefulShutdownEnabled(true)
                .securitySafeguards(List.of("Non-root UID 10001"))
                .build();

        when(deploymentBaselineService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/deployment/summary")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedStrategy").value("CONTAINERIZED_MODULAR_MONOLITH_WITH_DOCKER_COMPOSE"))
                .andExpect(jsonPath("$.totalDeployableUnits").value(2))
                .andExpect(jsonPath("$.nonRootExecutionEnforced").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/support/deployment/units returns 200 with deployable unit list")
    void testGetAllDeployableUnits() throws Exception {
        DeployableUnitDto unit = DeployableUnitDto.builder()
                .id("UNIT-HYRRAPP-CORE")
                .name("HirrApp Core Monolith")
                .repositoryLocation(".")
                .buildMethod("MAVEN_WRAPPER")
                .exposedPort(8080)
                .containerized(true)
                .status("VERIFIED_READY")
                .build();

        when(deploymentBaselineService.getAllDeployableUnits()).thenReturn(List.of(unit));

        mockMvc.perform(get("/api/v1/support/deployment/units")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("UNIT-HYRRAPP-CORE"))
                .andExpect(jsonPath("$[0].exposedPort").value(8080));
    }

    @Test
    @DisplayName("GET /api/v1/support/deployment/units/{id} returns 200 on hit and 404 on miss")
    void testGetDeployableUnitById() throws Exception {
        DeployableUnitDto unit = DeployableUnitDto.builder()
                .id("UNIT-HYRRAPP-CORE")
                .name("HirrApp Core Monolith")
                .build();

        when(deploymentBaselineService.getDeployableUnitById("UNIT-HYRRAPP-CORE")).thenReturn(Optional.of(unit));
        when(deploymentBaselineService.getDeployableUnitById("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/deployment/units/UNIT-HYRRAPP-CORE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("UNIT-HYRRAPP-CORE"));

        mockMvc.perform(get("/api/v1/support/deployment/units/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/deployment/infrastructure returns 200 with dependencies")
    void testGetInfrastructureDependencies() throws Exception {
        InfrastructureDependencyDto infra = InfrastructureDependencyDto.builder()
                .name("PostgreSQL")
                .serviceIdentifier("postgres")
                .defaultPort(5432)
                .build();

        when(deploymentBaselineService.getInfrastructureDependencies()).thenReturn(List.of(infra));

        mockMvc.perform(get("/api/v1/support/deployment/infrastructure"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].serviceIdentifier").value("postgres"))
                .andExpect(jsonPath("$[0].defaultPort").value(5432));
    }

    @Test
    @DisplayName("GET /api/v1/support/deployment/validate returns 200 with validation report")
    void testValidateDeploymentConfiguration() throws Exception {
        DeploymentValidationReportDto report = DeploymentValidationReportDto.builder()
                .valid(true)
                .totalChecks(8)
                .passedChecks(8)
                .errorCount(0)
                .warningCount(0)
                .errorMessages(List.of())
                .warningMessages(List.of())
                .verifiedInvariants(List.of("Non-root user enforced"))
                .build();

        when(deploymentBaselineService.validateDeploymentConfiguration()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/deployment/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalChecks").value(8));
    }
}


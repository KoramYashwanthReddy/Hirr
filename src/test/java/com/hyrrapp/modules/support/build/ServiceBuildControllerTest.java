package com.hyrrapp.modules.support.build;

import com.hyrrapp.modules.support.build.controller.ServiceBuildController;
import com.hyrrapp.modules.support.build.dto.*;
import com.hyrrapp.modules.support.build.service.ServiceBuildService;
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
class ServiceBuildControllerTest {

    @Mock
    private ServiceBuildService serviceBuildService;

    @InjectMocks
    private ServiceBuildController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/build/summary returns 200 and summary")
    void testGetSummary() throws Exception {
        ServiceBuildSummaryDto summary = ServiceBuildSummaryDto.builder()
                .architectureBaseline("MODULAR_MONOLITH")
                .javaVersion("21")
                .springBootVersion("4.1.1")
                .totalProjects(13)
                .verifiedProjects(6)
                .proposedServices(4)
                .existingPlatformServices(3)
                .totalDependencies(8)
                .totalBoundaryRules(5)
                .buildHealthy(true)
                .build();

        when(serviceBuildService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/build/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.architectureBaseline").value("MODULAR_MONOLITH"))
                .andExpect(jsonPath("$.javaVersion").value("21"))
                .andExpect(jsonPath("$.totalProjects").value(13))
                .andExpect(jsonPath("$.buildHealthy").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/support/build/projects returns 200 and project list")
    void testGetAllProjects() throws Exception {
        ServiceBuildProjectDto project = ServiceBuildProjectDto.builder()
                .id("PRJ-HYRRAPP-CORE")
                .name("HirrApp Application Core")
                .classification("APPLICATION_ROOT")
                .status("VERIFIED")
                .build();

        when(serviceBuildService.getAllProjects()).thenReturn(List.of(project));

        mockMvc.perform(get("/api/v1/support/build/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("PRJ-HYRRAPP-CORE"))
                .andExpect(jsonPath("$[0].classification").value("APPLICATION_ROOT"));
    }

    @Test
    @DisplayName("GET /api/v1/support/build/projects/{id} returns 200 or 404")
    void testGetProjectById() throws Exception {
        ServiceBuildProjectDto project = ServiceBuildProjectDto.builder()
                .id("PRJ-HYRRAPP-CORE")
                .name("HirrApp Application Core")
                .build();

        when(serviceBuildService.getProjectById("PRJ-HYRRAPP-CORE")).thenReturn(Optional.of(project));
        when(serviceBuildService.getProjectById("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/build/projects/PRJ-HYRRAPP-CORE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("PRJ-HYRRAPP-CORE"));

        mockMvc.perform(get("/api/v1/support/build/projects/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/build/dependencies returns 200 and dependencies")
    void testGetAllDependencies() throws Exception {
        BuildDependencyDto dep = BuildDependencyDto.builder()
                .source("MOD-SUPPORT-BUILD")
                .target("MOD-SUPPORT-GOVERNANCE")
                .type("COMPILE")
                .scope("INTERNAL_MODULE")
                .validationStatus("VALID")
                .build();

        when(serviceBuildService.getAllDependencies()).thenReturn(List.of(dep));

        mockMvc.perform(get("/api/v1/support/build/dependencies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].source").value("MOD-SUPPORT-BUILD"))
                .andExpect(jsonPath("$[0].target").value("MOD-SUPPORT-GOVERNANCE"));
    }

    @Test
    @DisplayName("GET /api/v1/support/build/validate returns 200 and validation report")
    void testValidateBuildGovernance() throws Exception {
        BuildValidationReportDto report = BuildValidationReportDto.builder()
                .valid(true)
                .totalProjectsChecked(13)
                .totalDependenciesChecked(8)
                .totalRulesEnforced(5)
                .circularDependencyCount(0)
                .forbiddenDependencyCount(0)
                .metadataErrorCount(0)
                .issues(Collections.emptyList())
                .build();

        when(serviceBuildService.validateBuildGovernance()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/build/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.circularDependencyCount").value(0));
    }
}


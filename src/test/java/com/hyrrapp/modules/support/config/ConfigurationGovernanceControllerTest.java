package com.hyrrapp.modules.support.config;

import com.hyrrapp.modules.support.config.controller.ConfigurationGovernanceController;
import com.hyrrapp.modules.support.config.dto.*;
import com.hyrrapp.modules.support.config.service.ConfigurationGovernanceService;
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
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ConfigurationGovernanceControllerTest {

    @Mock
    private ConfigurationGovernanceService service;

    @InjectMocks
    private ConfigurationGovernanceController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/config/summary returns 200 and summary")
    void testGetSummary() throws Exception {
        ConfigurationGovernanceSummaryDto summary = ConfigurationGovernanceSummaryDto.builder()
                .centralizationStrategy("REPOSITORY_GIT_GOVERNED_EXTERNALIZATION")
                .totalProperties(15)
                .requiredProperties(11)
                .optionalProperties(4)
                .secretProperties(4)
                .totalEnvironments(4)
                .governanceValid(true)
                .build();

        when(service.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/config/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.centralizationStrategy").value("REPOSITORY_GIT_GOVERNED_EXTERNALIZATION"))
                .andExpect(jsonPath("$.totalProperties").value(15))
                .andExpect(jsonPath("$.governanceValid").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/support/config/properties returns 200 and list")
    void testGetAllProperties() throws Exception {
        ConfigurationPropertyDto prop = ConfigurationPropertyDto.builder()
                .id("CFG-DB-URL")
                .propertyKey("spring.datasource.url")
                .category("INFRASTRUCTURE")
                .required(true)
                .build();

        when(service.getAllProperties()).thenReturn(List.of(prop));

        mockMvc.perform(get("/api/v1/support/config/properties"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("CFG-DB-URL"))
                .andExpect(jsonPath("$[0].propertyKey").value("spring.datasource.url"));
    }

    @Test
    @DisplayName("GET /api/v1/support/config/properties/{id} returns 200 or 404")
    void testGetPropertyById() throws Exception {
        ConfigurationPropertyDto prop = ConfigurationPropertyDto.builder()
                .id("CFG-DB-URL")
                .propertyKey("spring.datasource.url")
                .build();

        when(service.getPropertyById("CFG-DB-URL")).thenReturn(Optional.of(prop));
        when(service.getPropertyById("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/config/properties/CFG-DB-URL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("CFG-DB-URL"));

        mockMvc.perform(get("/api/v1/support/config/properties/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/config/environments/compare returns 200 and matrix")
    void testCompareEnvironments() throws Exception {
        EnvironmentComparisonDto comp = EnvironmentComparisonDto.builder()
                .propertyKey("spring.datasource.url")
                .owningModule("PRJ-HYRRAPP-CORE")
                .category("INFRASTRUCTURE")
                .secret(false)
                .valuesByEnvironment(Map.of("dev", "jdbc:postgresql://localhost:5432/hyrrapp", "prod", "jdbc:postgresql://prod-db:5432/hyrrapp"))
                .consistent(true)
                .build();

        when(service.compareEnvironments()).thenReturn(List.of(comp));

        mockMvc.perform(get("/api/v1/support/config/environments/compare"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].propertyKey").value("spring.datasource.url"))
                .andExpect(jsonPath("$[0].valuesByEnvironment.dev").value("jdbc:postgresql://localhost:5432/hyrrapp"));
    }

    @Test
    @DisplayName("GET /api/v1/support/config/validate returns 200 and validation report")
    void testValidateConfigurationGovernance() throws Exception {
        ConfigurationValidationReportDto report = ConfigurationValidationReportDto.builder()
                .valid(true)
                .totalPropertiesChecked(15)
                .requiredPropertiesChecked(11)
                .secretPropertiesChecked(4)
                .missingMandatoryPropertiesCount(0)
                .unsafeProductionDefaultsCount(0)
                .duplicateOwnershipCount(0)
                .missingDocumentationCount(0)
                .issues(Collections.emptyList())
                .build();

        when(service.validateConfigurationGovernance()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/config/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.unsafeProductionDefaultsCount").value(0));
    }
}


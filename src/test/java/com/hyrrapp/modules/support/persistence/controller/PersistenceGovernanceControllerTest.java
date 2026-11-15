package com.hyrrapp.modules.support.persistence.controller;

import com.hyrrapp.modules.support.persistence.dto.*;
import com.hyrrapp.modules.support.persistence.service.PersistenceGovernanceService;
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
class PersistenceGovernanceControllerTest {

    @Mock
    private PersistenceGovernanceService persistenceGovernanceService;

    @InjectMocks
    private PersistenceGovernanceController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/persistence/summary returns 200 with summary payload")
    void testGetSummary() throws Exception {
        PersistenceGovernanceSummaryDto summary = PersistenceGovernanceSummaryDto.builder()
                .selectedModel("LOGICAL_AND_SCHEMA_BOUNDARIES_WITHIN_SHARED_POSTGRESQL")
                .totalDomains(7)
                .implementedDomains(5)
                .plannedDomains(2)
                .totalOwnedTables(35)
                .governanceRules(List.of("Strict DTO boundary enforced"))
                .build();

        when(persistenceGovernanceService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/persistence/summary")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedModel").value("LOGICAL_AND_SCHEMA_BOUNDARIES_WITHIN_SHARED_POSTGRESQL"))
                .andExpect(jsonPath("$.totalDomains").value(7))
                .andExpect(jsonPath("$.totalOwnedTables").value(35));
    }

    @Test
    @DisplayName("GET /api/v1/support/persistence/domains returns 200 with domain list")
    void testGetAllDomains() throws Exception {
        PersistenceDomainDto domain = PersistenceDomainDto.builder()
                .domainId("DOM-AUTH-IDENTITY")
                .name("Platform Authentication & Identity Domain")
                .authoritativeOwner("com.hyrrapp.modules.auth")
                .status("IMPLEMENTED_VERIFIED")
                .build();

        when(persistenceGovernanceService.getAllDomains()).thenReturn(List.of(domain));

        mockMvc.perform(get("/api/v1/support/persistence/domains")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].domainId").value("DOM-AUTH-IDENTITY"))
                .andExpect(jsonPath("$[0].authoritativeOwner").value("com.hyrrapp.modules.auth"));
    }

    @Test
    @DisplayName("GET /api/v1/support/persistence/domains/{id} returns 200 on hit and 404 on miss")
    void testGetDomainById() throws Exception {
        PersistenceDomainDto domain = PersistenceDomainDto.builder()
                .domainId("DOM-COMPANY-WORKSPACE")
                .name("Company Workspace")
                .build();

        when(persistenceGovernanceService.getDomainById("DOM-COMPANY-WORKSPACE")).thenReturn(Optional.of(domain));
        when(persistenceGovernanceService.getDomainById("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/persistence/domains/DOM-COMPANY-WORKSPACE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domainId").value("DOM-COMPANY-WORKSPACE"));

        mockMvc.perform(get("/api/v1/support/persistence/domains/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/persistence/dependencies returns 200 with dependencies")
    void testGetCrossDomainDependencies() throws Exception {
        CrossDomainDependencyDto dep = CrossDomainDependencyDto.builder()
                .sourceDomain("DOM-APPLICATIONS-LIFECYCLE")
                .targetDomain("DOM-JOBS-RECRUITMENT")
                .compliantWithGovernance(true)
                .build();

        when(persistenceGovernanceService.getCrossDomainDependencies()).thenReturn(List.of(dep));

        mockMvc.perform(get("/api/v1/support/persistence/dependencies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sourceDomain").value("DOM-APPLICATIONS-LIFECYCLE"))
                .andExpect(jsonPath("$[0].compliantWithGovernance").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/support/persistence/validate returns 200 with validation report")
    void testValidatePersistenceGovernance() throws Exception {
        PersistenceValidationReportDto report = PersistenceValidationReportDto.builder()
                .valid(true)
                .totalDomainsChecked(7)
                .passedChecks(7)
                .errorCount(0)
                .warningCount(0)
                .errorMessages(List.of())
                .warningMessages(List.of())
                .verifiedInvariants(List.of("Shared PostgreSQL baseline verified"))
                .build();

        when(persistenceGovernanceService.validatePersistenceGovernance()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/persistence/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalDomainsChecked").value(7));
    }
}


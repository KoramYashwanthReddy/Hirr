package com.hyrrapp.modules.support.governance;

import com.hyrrapp.modules.support.governance.controller.ArchitectureGovernanceController;
import com.hyrrapp.modules.support.governance.dto.ArchitectureDecisionRecordDto;
import com.hyrrapp.modules.support.governance.dto.ArchitectureGovernanceSummaryDto;
import com.hyrrapp.modules.support.governance.dto.GovernanceValidationReportDto;
import com.hyrrapp.modules.support.governance.dto.ModuleAcceptanceCriterionDto;
import com.hyrrapp.modules.support.governance.dto.NonFunctionalRequirementDto;
import com.hyrrapp.modules.support.governance.service.ArchitectureGovernanceService;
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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ArchitectureGovernanceControllerTest {

    @Mock
    private ArchitectureGovernanceService governanceService;

    @InjectMocks
    private ArchitectureGovernanceController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/governance/summary returns 200 and summary")
    void testGetSummary() throws Exception {
        ArchitectureGovernanceSummaryDto summary = ArchitectureGovernanceSummaryDto.builder()
                .system("HirrApp Enterprise Support Platform")
                .module(5)
                .roadmapTotalModules(120)
                .totalAdrs(6)
                .acceptedAdrs(5)
                .totalNfrs(6)
                .verifiedNfrs(5)
                .build();

        when(governanceService.getGovernanceSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/governance/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.system").value("HirrApp Enterprise Support Platform"))
                .andExpect(jsonPath("$.totalAdrs").value(6));
    }

    @Test
    @DisplayName("GET /api/v1/support/governance/adrs returns list of ADRs")
    void testListAdrs() throws Exception {
        ArchitectureDecisionRecordDto adr = ArchitectureDecisionRecordDto.builder()
                .adrId("ADR-0001")
                .title("Modular Monolith")
                .status("ACCEPTED")
                .build();

        when(governanceService.listAdrs(null, null)).thenReturn(List.of(adr));

        mockMvc.perform(get("/api/v1/support/governance/adrs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].adrId").value("ADR-0001"));
    }

    @Test
    @DisplayName("GET /api/v1/support/governance/nfrs returns list of NFRs")
    void testListNfrs() throws Exception {
        NonFunctionalRequirementDto nfr = NonFunctionalRequirementDto.builder()
                .nfrId("SUP-NFR-0001")
                .title("Response Time")
                .priority("P1")
                .build();

        when(governanceService.listNfrs(null, null, null)).thenReturn(List.of(nfr));

        mockMvc.perform(get("/api/v1/support/governance/nfrs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nfrId").value("SUP-NFR-0001"));
    }

    @Test
    @DisplayName("GET /api/v1/support/governance/acceptance-criteria returns criteria")
    void testListAcceptanceCriteria() throws Exception {
        ModuleAcceptanceCriterionDto criterion = ModuleAcceptanceCriterionDto.builder()
                .moduleNumber(1)
                .moduleName("Complete Support System Repository Audit & Existing Functionality Assessment")
                .acceptanceStatus("PASS")
                .build();

        when(governanceService.listAcceptanceCriteria()).thenReturn(List.of(criterion));

        mockMvc.perform(get("/api/v1/support/governance/acceptance-criteria"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].moduleNumber").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/support/governance/validate returns validation report")
    void testValidateGovernance() throws Exception {
        GovernanceValidationReportDto report = GovernanceValidationReportDto.builder()
                .valid(true)
                .totalAdrsChecked(6)
                .errors(Collections.emptyList())
                .warnings(Collections.emptyList())
                .validationSummary("All governance checks pass")
                .build();

        when(governanceService.validateGovernance()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/governance/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));
    }
}


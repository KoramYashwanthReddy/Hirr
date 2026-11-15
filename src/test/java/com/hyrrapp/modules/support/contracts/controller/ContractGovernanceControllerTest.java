package com.hyrrapp.modules.support.contracts.controller;

import com.hyrrapp.modules.support.contracts.dto.*;
import com.hyrrapp.modules.support.contracts.service.ContractGovernanceService;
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
class ContractGovernanceControllerTest {

    @Mock
    private ContractGovernanceService contractGovernanceService;

    @InjectMocks
    private ContractGovernanceController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/contracts/summary returns 200 with summary payload")
    void testGetSummary() throws Exception {
        ContractGovernanceSummaryDto summary = ContractGovernanceSummaryDto.builder()
                .versioningStrategy("URI_PATH_PREFIX_AND_SEMVER")
                .canonicalPrefix("/api/v1")
                .errorSchemaStandard("RFC_7807_ALIGNED_ERROR_RESPONSE")
                .totalContracts(17)
                .verifiedContracts(16)
                .plannedContracts(1)
                .internalMeshContracts(1)
                .externalContracts(16)
                .compatibilityRules(List.of("Zero JPA entities exposed"))
                .build();

        when(contractGovernanceService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/contracts/summary")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canonicalPrefix").value("/api/v1"))
                .andExpect(jsonPath("$.totalContracts").value(17))
                .andExpect(jsonPath("$.verifiedContracts").value(16));
    }

    @Test
    @DisplayName("GET /api/v1/support/contracts returns 200 with contract array")
    void testGetAllContracts() throws Exception {
        ApiContractDto contract = ApiContractDto.builder()
                .contractId("CTR-APPLICATIONS-V1")
                .name("Job Application Contract")
                .basePath("/api/v1/applications")
                .version("v1")
                .status("IMPLEMENTED_VERIFIED")
                .build();

        when(contractGovernanceService.getAllContracts()).thenReturn(List.of(contract));

        mockMvc.perform(get("/api/v1/support/contracts")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].contractId").value("CTR-APPLICATIONS-V1"))
                .andExpect(jsonPath("$[0].basePath").value("/api/v1/applications"));
    }

    @Test
    @DisplayName("GET /api/v1/support/contracts/{id} returns 200 on hit and 404 on miss")
    void testGetContractById() throws Exception {
        ApiContractDto contract = ApiContractDto.builder()
                .contractId("CTR-AUTH-V1")
                .name("Authentication")
                .build();

        when(contractGovernanceService.getContractById("CTR-AUTH-V1")).thenReturn(Optional.of(contract));
        when(contractGovernanceService.getContractById("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/contracts/CTR-AUTH-V1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractId").value("CTR-AUTH-V1"));

        mockMvc.perform(get("/api/v1/support/contracts/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/contracts/validate returns 200 with validation report")
    void testValidateContractGovernance() throws Exception {
        ContractValidationReportDto report = ContractValidationReportDto.builder()
                .valid(true)
                .totalContractsChecked(17)
                .passedChecks(17)
                .errorCount(0)
                .warningCount(0)
                .errorMessages(List.of())
                .warningMessages(List.of())
                .verifiedInvariants(List.of("Strict DTO boundary enforced"))
                .build();

        when(contractGovernanceService.validateContractGovernance()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/contracts/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalContractsChecked").value(17));
    }

    @Test
    @DisplayName("GET /api/v1/support/contracts/{id}/compatibility returns 200 with compatibility check")
    void testCheckCompatibility() throws Exception {
        ContractCompatibilityCheckDto check = ContractCompatibilityCheckDto.builder()
                .contractId("CTR-APPLICATIONS-V1")
                .targetVersion("v1")
                .backwardCompatible(true)
                .breakingChanges(List.of())
                .nonBreakingChanges(List.of("Added optional fields"))
                .migrationAdvice("Safe to deploy.")
                .build();

        when(contractGovernanceService.checkCompatibility("CTR-APPLICATIONS-V1")).thenReturn(check);

        mockMvc.perform(get("/api/v1/support/contracts/CTR-APPLICATIONS-V1/compatibility"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backwardCompatible").value(true))
                .andExpect(jsonPath("$.migrationAdvice").value("Safe to deploy."));
    }
}


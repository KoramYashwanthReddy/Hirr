package com.hyrrapp.modules.support.matrix;

import com.hyrrapp.modules.support.matrix.controller.ServiceMatrixController;
import com.hyrrapp.modules.support.matrix.dto.InteractionContractDto;
import com.hyrrapp.modules.support.matrix.dto.MasterServiceInventoryDto;
import com.hyrrapp.modules.support.matrix.dto.MatrixValidationReportDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceDependencyDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceResponsibilityDto;
import com.hyrrapp.modules.support.matrix.service.ServiceMatrixService;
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
class ServiceMatrixControllerTest {

    @Mock
    private ServiceMatrixService matrixService;

    @InjectMocks
    private ServiceMatrixController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/matrix/inventory returns 200 and master inventory")
    void testGetMasterInventory() throws Exception {
        MasterServiceInventoryDto inv = MasterServiceInventoryDto.builder()
                .system("HirrApp Enterprise Support Platform")
                .module(4)
                .roadmapTotalModules(120)
                .totalServices(9)
                .existingVerifiedServices(3)
                .proposedServices(6)
                .build();

        when(matrixService.getMasterInventory()).thenReturn(inv);

        mockMvc.perform(get("/api/v1/support/matrix/inventory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.system").value("HirrApp Enterprise Support Platform"))
                .andExpect(jsonPath("$.totalServices").value(9));
    }

    @Test
    @DisplayName("GET /api/v1/support/matrix/services returns list of services")
    void testListServices() throws Exception {
        ServiceResponsibilityDto svc = ServiceResponsibilityDto.builder()
                .serviceId("SVC-SUPPORT-CORE")
                .name("Core Service")
                .build();

        when(matrixService.listServices(null, null)).thenReturn(List.of(svc));

        mockMvc.perform(get("/api/v1/support/matrix/services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].serviceId").value("SVC-SUPPORT-CORE"));
    }

    @Test
    @DisplayName("GET /api/v1/support/matrix/dependencies returns list of dependencies")
    void testListDependencies() throws Exception {
        ServiceDependencyDto dep = ServiceDependencyDto.builder()
                .dependencyId("DEP-CORE-TO-AUTH")
                .sourceService("SVC-SUPPORT-CORE")
                .targetService("SVC-HIRRAPP-AUTH")
                .build();

        when(matrixService.listDependencies(null, null)).thenReturn(List.of(dep));

        mockMvc.perform(get("/api/v1/support/matrix/dependencies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].dependencyId").value("DEP-CORE-TO-AUTH"));
    }

    @Test
    @DisplayName("GET /api/v1/support/matrix/contracts returns list of interaction contracts")
    void testListContracts() throws Exception {
        InteractionContractDto ctr = InteractionContractDto.builder()
                .contractId("CTR-TICKET-INTAKE-V1")
                .name("Ticket Intake Contract")
                .build();

        when(matrixService.listContracts()).thenReturn(List.of(ctr));

        mockMvc.perform(get("/api/v1/support/matrix/contracts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].contractId").value("CTR-TICKET-INTAKE-V1"));
    }

    @Test
    @DisplayName("GET /api/v1/support/matrix/validate returns validation results")
    void testValidateMatrix() throws Exception {
        MatrixValidationReportDto report = MatrixValidationReportDto.builder()
                .valid(true)
                .totalServicesChecked(9)
                .errors(Collections.emptyList())
                .warnings(Collections.emptyList())
                .validationSummary("All matrix checks passed")
                .build();

        when(matrixService.validateMatrix()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/matrix/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalServicesChecked").value(9));
    }
}


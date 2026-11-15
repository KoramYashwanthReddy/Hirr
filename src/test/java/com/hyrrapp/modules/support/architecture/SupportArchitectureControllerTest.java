package com.hyrrapp.modules.support.architecture;

import com.hyrrapp.modules.support.architecture.controller.SupportArchitectureController;
import com.hyrrapp.modules.support.architecture.dto.ArchitectureValidationReportDto;
import com.hyrrapp.modules.support.architecture.dto.BoundedContextDto;
import com.hyrrapp.modules.support.architecture.dto.CandidateServiceDto;
import com.hyrrapp.modules.support.architecture.dto.SupportArchitectureOverviewDto;
import com.hyrrapp.modules.support.architecture.service.SupportArchitectureService;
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
class SupportArchitectureControllerTest {

    @Mock
    private SupportArchitectureService service;

    @InjectMocks
    private SupportArchitectureController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/architecture/overview returns 200 and overview")
    void testGetOverview() throws Exception {
        SupportArchitectureOverviewDto dto = SupportArchitectureOverviewDto.builder()
                .system("HirrApp Enterprise Support Platform")
                .module(3)
                .roadmapTotalModules(120)
                .totalBoundedContexts(10)
                .totalCandidateServices(6)
                .build();

        when(service.getArchitectureOverview()).thenReturn(dto);

        mockMvc.perform(get("/api/v1/support/architecture/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.system").value("HirrApp Enterprise Support Platform"))
                .andExpect(jsonPath("$.roadmapTotalModules").value(120));
    }

    @Test
    @DisplayName("GET /api/v1/support/architecture/contexts returns 200 and contexts list")
    void testListBoundedContexts() throws Exception {
        BoundedContextDto ctx = BoundedContextDto.builder()
                .contextId("CTX-TICKET-CORE")
                .name("Support Ticket & Case Management")
                .build();

        when(service.listBoundedContexts()).thenReturn(List.of(ctx));

        mockMvc.perform(get("/api/v1/support/architecture/contexts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].contextId").value("CTX-TICKET-CORE"));
    }

    @Test
    @DisplayName("GET /api/v1/support/architecture/services returns 200 and candidate services")
    void testListCandidateServices() throws Exception {
        CandidateServiceDto svc = CandidateServiceDto.builder()
                .serviceId("SVC-SUPPORT-CORE")
                .name("Support Core Service")
                .build();

        when(service.listCandidateServices()).thenReturn(List.of(svc));

        mockMvc.perform(get("/api/v1/support/architecture/services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].serviceId").value("SVC-SUPPORT-CORE"));
    }

    @Test
    @DisplayName("GET /api/v1/support/architecture/validate returns 200 and validation report")
    void testValidateArchitecture() throws Exception {
        ArchitectureValidationReportDto report = ArchitectureValidationReportDto.builder()
                .valid(true)
                .totalContextsChecked(10)
                .errors(Collections.emptyList())
                .warnings(Collections.emptyList())
                .validationSummary("All checks pass")
                .build();

        when(service.validateArchitecture()).thenReturn(report);

        mockMvc.perform(get("/api/v1/support/architecture/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalContextsChecked").value(10));
    }
}


package com.hyrrapp.modules.support.requirements;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.requirements.controller.SupportRequirementsController;
import com.hyrrapp.modules.support.requirements.dto.RequirementsSummaryDto;
import com.hyrrapp.modules.support.requirements.dto.RoadmapTraceabilityDto;
import com.hyrrapp.modules.support.requirements.dto.SupportRequirementDto;
import com.hyrrapp.modules.support.requirements.dto.SupportWorkflowDto;
import com.hyrrapp.modules.support.requirements.dto.UpdateRequirementStatusRequest;
import com.hyrrapp.modules.support.requirements.entity.RequirementCategory;
import com.hyrrapp.modules.support.requirements.entity.RequirementPriority;
import com.hyrrapp.modules.support.requirements.entity.RequirementStatus;
import com.hyrrapp.modules.support.requirements.entity.WorkflowCategory;
import com.hyrrapp.modules.support.requirements.service.SupportRequirementsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SupportRequirementsControllerTest {

    @Mock
    private SupportRequirementsService service;

    @InjectMocks
    private SupportRequirementsController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("GET /api/v1/support/requirements/summary returns 200 and summary")
    void testGetSummary() throws Exception {
        RequirementsSummaryDto dto = RequirementsSummaryDto.builder()
                .totalRequirements(14L)
                .functionalRequirements(8L)
                .nonFunctionalRequirements(2L)
                .securityRequirements(2L)
                .businessRuleRequirements(2L)
                .requirementsByPriority(Collections.emptyMap())
                .requirementsByStatus(Collections.emptyMap())
                .requirementsByDomain(Collections.emptyMap())
                .build();

        when(service.getSummaryMetrics()).thenReturn(dto);

        mockMvc.perform(get("/api/v1/support/requirements/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequirements").value(14))
                .andExpect(jsonPath("$.functionalRequirements").value(8));
    }

    @Test
    @DisplayName("GET /api/v1/support/requirements returns paginated search results")
    void testSearchRequirements() throws Exception {
        SupportRequirementDto req = SupportRequirementDto.builder()
                .reqId("SUP-FR-0001")
                .title("Ticket Intake Portal")
                .category(RequirementCategory.FUNCTIONAL)
                .priority(RequirementPriority.MANDATORY)
                .status(RequirementStatus.APPROVED)
                .build();

        PageImpl<SupportRequirementDto> pageResult = new PageImpl<>(List.of(req), PageRequest.of(0, 20), 1);
        when(service.searchRequirements(any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(pageResult);

        mockMvc.perform(get("/api/v1/support/requirements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].reqId").value("SUP-FR-0001"));
    }

    @Test
    @DisplayName("GET /api/v1/support/requirements/{id} returns single requirement")
    void testGetRequirementById() throws Exception {
        SupportRequirementDto req = SupportRequirementDto.builder()
                .reqId("SUP-FR-0001")
                .title("Ticket Intake Portal")
                .build();

        when(service.getRequirementById("SUP-FR-0001")).thenReturn(req);

        mockMvc.perform(get("/api/v1/support/requirements/SUP-FR-0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reqId").value("SUP-FR-0001"));
    }

    @Test
    @DisplayName("GET /api/v1/support/requirements/workflows returns list of workflows")
    void testGetWorkflows() throws Exception {
        SupportWorkflowDto wf = SupportWorkflowDto.builder()
                .workflowId("WF-CUST-USER-01")
                .title("Individual User Ticket Submission Journey")
                .category(WorkflowCategory.CUSTOMER_JOURNEY)
                .build();

        when(service.listWorkflows(any())).thenReturn(List.of(wf));

        mockMvc.perform(get("/api/v1/support/requirements/workflows"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].workflowId").value("WF-CUST-USER-01"));
    }

    @Test
    @DisplayName("GET /api/v1/support/requirements/traceability returns 24 phases and 120 modules")
    void testGetTraceability() throws Exception {
        RoadmapTraceabilityDto dto = RoadmapTraceabilityDto.builder()
                .totalPhases(24)
                .totalModules(120)
                .phases(Collections.emptyList())
                .build();

        when(service.get120ModuleTraceability()).thenReturn(dto);

        mockMvc.perform(get("/api/v1/support/requirements/traceability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPhases").value(24))
                .andExpect(jsonPath("$.totalModules").value(120));
    }

    @Test
    @DisplayName("PUT /api/v1/support/requirements/{id}/status updates status and returns 200")
    void testUpdateStatus() throws Exception {
        UpdateRequirementStatusRequest request = new UpdateRequirementStatusRequest();
        request.setStatus(RequirementStatus.IMPLEMENTED);
        request.setReason("Verified tests pass");

        SupportRequirementDto updated = SupportRequirementDto.builder()
                .reqId("SUP-FR-0001")
                .status(RequirementStatus.IMPLEMENTED)
                .build();

        when(service.updateRequirementStatus(eq("SUP-FR-0001"), any(UpdateRequirementStatusRequest.class), any()))
                .thenReturn(updated);

        mockMvc.perform(put("/api/v1/support/requirements/SUP-FR-0001/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IMPLEMENTED"));
    }
}

package com.hyrrapp.modules.support.ticket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.ticket.priority.controller.TicketPriorityClassificationController;
import com.hyrrapp.modules.support.ticket.priority.dto.CreateClassificationDefinitionRequest;
import com.hyrrapp.modules.support.ticket.priority.service.impl.TicketPriorityClassificationServiceImpl;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TicketPriorityClassificationControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TicketPriorityClassificationServiceImpl priorityService = new TicketPriorityClassificationServiceImpl();
        priorityService.init();

        SupportTicketServiceImpl ticketService = new SupportTicketServiceImpl(null, null, null, null, priorityService);
        ticketService.init();

        TicketPriorityClassificationController controller = new TicketPriorityClassificationController(
                priorityService, ticketService, null);

        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/priority-classification/summary returns catalog metrics")
    void testGetSummary() throws Exception {
        mockMvc.perform(get("/api/v1/support/priority-classification/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPriorities", is(5)))
                .andExpect(jsonPath("$.totalSeverities", is(4)))
                .andExpect(jsonPath("$.totalUrgencies", is(4)))
                .andExpect(jsonPath("$.totalImpacts", is(5)))
                .andExpect(jsonPath("$.totalMatrixRules", is(16)))
                .andExpect(jsonPath("$.securityInvariants", hasSize(greaterThanOrEqualTo(5))));
    }

    @Test
    @DisplayName("GET /api/v1/support/priority-classification/options returns classification options")
    void testGetOptions() throws Exception {
        mockMvc.perform(get("/api/v1/support/priority-classification/options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priorities", notNullValue()))
                .andExpect(jsonPath("$.urgencies", notNullValue()))
                .andExpect(jsonPath("$.impacts", notNullValue()));
    }

    @Test
    @DisplayName("GET /api/v1/support/priority-classification/priorities returns all active priorities")
    void testGetPriorities() throws Exception {
        mockMvc.perform(get("/api/v1/support/priority-classification/priorities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].code", is("CRITICAL")))
                .andExpect(jsonPath("$[4].code", is("LOW")));
    }

    @Test
    @DisplayName("GET /api/v1/support/priority-classification/severities returns all active severities")
    void testGetSeverities() throws Exception {
        mockMvc.perform(get("/api/v1/support/priority-classification/severities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].code", is("SEV_1")))
                .andExpect(jsonPath("$[3].code", is("SEV_4")));
    }

    @Test
    @DisplayName("GET /api/v1/support/priority-classification/urgencies returns all active urgencies")
    void testGetUrgencies() throws Exception {
        mockMvc.perform(get("/api/v1/support/priority-classification/urgencies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].code", is("CRITICAL")));
    }

    @Test
    @DisplayName("GET /api/v1/support/priority-classification/impacts returns all active impacts")
    void testGetImpacts() throws Exception {
        mockMvc.perform(get("/api/v1/support/priority-classification/impacts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].code", is("PLATFORM_WIDE")));
    }

    @Test
    @DisplayName("POST /api/v1/support/priority-classification/recommend calculates deterministic recommendation")
    void testRecommendPriority() throws Exception {
        Map<String, String> payload = Map.of(
                "severity", "SEV_1",
                "urgency", "CRITICAL",
                "impact", "INDIVIDUAL_USER"
        );

        mockMvc.perform(post("/api/v1/support/priority-classification/recommend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedPriority", is("CRITICAL")))
                .andExpect(jsonPath("$.severityCode", is("SEV_1")))
                .andExpect(jsonPath("$.urgencyCode", is("CRITICAL")));
    }

    @Test
    @DisplayName("POST /api/v1/support/priority-classification/admin/priorities creates new priority definition")
    void testCreatePriorityAdmin() throws Exception {
        CreateClassificationDefinitionRequest request = CreateClassificationDefinitionRequest.builder()
                .dimension("PRIORITY")
                .code("P1_CRITICAL")
                .name("Tier 1 Critical")
                .description("Production incident")
                .rankOrder(1)
                .active(true)
                .displayColor("#ff0000")
                .build();

        mockMvc.perform(post("/api/v1/support/priority-classification/admin/priorities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code", is("P1_CRITICAL")))
                .andExpect(jsonPath("$.name", is("Tier 1 Critical")));
    }
}


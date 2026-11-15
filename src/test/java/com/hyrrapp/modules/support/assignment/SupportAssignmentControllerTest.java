package com.hyrrapp.modules.support.assignment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.assignment.controller.SupportAssignmentController;
import com.hyrrapp.modules.support.assignment.controller.SupportEligibleAgentsController;
import com.hyrrapp.modules.support.assignment.dto.*;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("SupportAssignmentController & EligibleAgentsController Integration Tests")
class SupportAssignmentControllerTest {

    private MockMvc mockMvcAssignment;
    private MockMvc mockMvcAgents;
    private SupportAssignmentService assignmentService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        assignmentService = Mockito.mock(SupportAssignmentService.class);
        objectMapper = new ObjectMapper();

        mockMvcAssignment = MockMvcBuilders.standaloneSetup(new SupportAssignmentController(assignmentService)).build();
        mockMvcAgents = MockMvcBuilders.standaloneSetup(new SupportEligibleAgentsController(assignmentService)).build();

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "agent@hyrrapp.com", "n/a", List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{ref}/assignment returns current assignment")
    void testGetCurrentAssignment() throws Exception {
        CurrentAssignmentDto dto = new CurrentAssignmentDto(
                "HIRR-TCK-001", 101L, "Sarah Agent", "agent@hyrrapp.com",
                "QUEUE-GENERAL-INTAKE", "General Intake", Instant.now(), 2L
        );
        when(assignmentService.getCurrentAssignment("HIRR-TCK-001")).thenReturn(dto);

        mockMvcAssignment.perform(get("/api/v1/support/tickets/HIRR-TCK-001/assignment"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketReference").value("HIRR-TCK-001"))
                .andExpect(jsonPath("$.assignedAgentId").value(101))
                .andExpect(jsonPath("$.assignedAgentName").value("Sarah Agent"));
    }

    @Test
    @DisplayName("PUT /api/v1/support/tickets/{ref}/assignment assigns agent")
    void testAssignTicketEndpoint() throws Exception {
        AssignTicketRequest req = new AssignTicketRequest(101L, "Assigning to Sarah", 1L);
        CurrentAssignmentDto dto = new CurrentAssignmentDto(
                "HIRR-TCK-001", 101L, "Sarah Agent", "agent@hyrrapp.com",
                "QUEUE-GENERAL-INTAKE", "General Intake", Instant.now(), 2L
        );
        when(assignmentService.assignTicket(eq("HIRR-TCK-001"), any(AssignTicketRequest.class), anyLong(), anyString()))
                .thenReturn(dto);

        mockMvcAssignment.perform(put("/api/v1/support/tickets/HIRR-TCK-001/assignment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedAgentId").value(101));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{ref}/transfer executes transfer")
    void testTransferTicketEndpoint() throws Exception {
        TransferTicketRequest req = new TransferTicketRequest(102L, "QUEUE-BILLING-FINANCE", "Billing question", "Handoff", 1L);
        CurrentAssignmentDto dto = new CurrentAssignmentDto(
                "HIRR-TCK-001", 102L, "Bob Billing", "finance.support@hyrrapp.com",
                "QUEUE-BILLING-FINANCE", "Billing & Finance", Instant.now(), 2L
        );
        when(assignmentService.transferTicket(eq("HIRR-TCK-001"), any(TransferTicketRequest.class), anyLong(), anyString()))
                .thenReturn(dto);

        mockMvcAssignment.perform(post("/api/v1/support/tickets/HIRR-TCK-001/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedAgentId").value(102))
                .andExpect(jsonPath("$.assignedQueueId").value("QUEUE-BILLING-FINANCE"));
    }

    @Test
    @DisplayName("DELETE /api/v1/support/tickets/{ref}/assignment unassigns ticket")
    void testUnassignTicketEndpoint() throws Exception {
        UnassignTicketRequest req = new UnassignTicketRequest("Returning to pool", 2L);
        CurrentAssignmentDto dto = new CurrentAssignmentDto(
                "HIRR-TCK-001", null, null, null,
                "QUEUE-GENERAL-INTAKE", "General Intake", null, 3L
        );
        when(assignmentService.unassignTicket(eq("HIRR-TCK-001"), any(UnassignTicketRequest.class), anyLong(), anyString()))
                .thenReturn(dto);

        mockMvcAssignment.perform(delete("/api/v1/support/tickets/HIRR-TCK-001/assignment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedAgentId").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/v1/support/queues/{queueId}/eligible-agents returns eligible agent list")
    void testGetEligibleAgentsEndpoint() throws Exception {
        EligibleAgentDto agent = new EligibleAgentDto(
                101L, "agent@hyrrapp.com", "Sarah Agent", "ROLE_SUPPORT_AGENT",
                "GLOBAL", true, List.of("QUEUE-GENERAL-INTAKE")
        );
        when(assignmentService.getEligibleAgents(eq("QUEUE-GENERAL-INTAKE"), any())).thenReturn(List.of(agent));

        mockMvcAgents.perform(get("/api/v1/support/queues/QUEUE-GENERAL-INTAKE/eligible-agents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(101))
                .andExpect(jsonPath("$[0].displayName").value("Sarah Agent"));
    }
}


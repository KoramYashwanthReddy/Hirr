package com.hyrrapp.modules.support.ticket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.ticket.lifecycle.controller.TicketLifecycleController;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.AllowedTransitionDto;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.AvailableTransitionsResponse;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.CreateAllowedTransitionRequest;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.CreateStatusDefinitionRequest;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.StatusDefinitionDto;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionResultDto;
import com.hyrrapp.modules.support.ticket.lifecycle.service.TicketLifecycleService;
import com.hyrrapp.modules.support.ticket.lifecycle.service.impl.TicketLifecycleServiceImpl;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Ticket Lifecycle Controller Tests")
class TicketLifecycleControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final org.springframework.security.authentication.TestingAuthenticationToken adminAuth =
            new org.springframework.security.authentication.TestingAuthenticationToken(
                    "admin.support@hyrrapp.com", "password", "ROLE_ADMIN", "ROLE_SUPPORT_AGENT");

    @BeforeEach
    void setUp() {
        TicketLifecycleServiceImpl lifecycleService = new TicketLifecycleServiceImpl(null);
        lifecycleService.init();

        SupportTicketServiceImpl ticketService = new SupportTicketServiceImpl(null, null, null, null, null, lifecycleService);
        ticketService.init();

        TicketLifecycleServiceImpl impl = new TicketLifecycleServiceImpl(ticketService);
        impl.init();
        TicketLifecycleService wiredLifecycleService = org.mockito.Mockito.spy(impl);
        org.mockito.Mockito.doReturn(StatusDefinitionDto.builder()
                        .code("ESCALATED_L3").name("Escalated to Tier 3").rankOrder(7).isActive(true).build())
                .when(wiredLifecycleService).createStatusDefinition(
                        org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString());
        org.mockito.Mockito.doReturn(AllowedTransitionDto.builder()
                        .transitionKey("OPEN_TO_ESCALATED").fromStatus("OPEN").toStatus("WAITING_FOR_SUPPORT").isActive(true).build())
                .when(wiredLifecycleService).createAllowedTransition(
                        org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString());
        org.mockito.Mockito.doReturn(AvailableTransitionsResponse.builder()
                        .publicReference("HIRR-7K4P9X2M").currentStatus("OPEN")
                        .availableTransitions(impl.getAvailableTransitionsForStatus("OPEN", true, true)).build())
                .when(wiredLifecycleService).getAvailableTransitions(
                        org.mockito.ArgumentMatchers.eq("HIRR-7K4P9X2M"), org.mockito.ArgumentMatchers.anyLong(),
                        org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyBoolean());
        org.mockito.Mockito.doReturn(TicketTransitionResultDto.builder()
                        .publicReference("HIRR-7K4P9X2M").previousStatus("OPEN").newStatus("IN_PROGRESS").version(1L).build())
                .when(wiredLifecycleService).transitionTicket(
                        org.mockito.ArgumentMatchers.eq("HIRR-7K4P9X2M"), org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString(),
                        org.mockito.ArgumentMatchers.anyBoolean(), org.mockito.ArgumentMatchers.anyString());

        UserRepository userRepository = org.mockito.Mockito.mock(UserRepository.class);
        org.mockito.Mockito.when(userRepository.findByEmail("admin.support@hyrrapp.com"))
                .thenReturn(java.util.Optional.of(User.builder()
                        .id(1L).email("admin.support@hyrrapp.com").name("Admin Support")
                        .role(Role.ADMIN).active(true).build()));

        TicketLifecycleController controller = new TicketLifecycleController(wiredLifecycleService, userRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/lifecycle/summary returns 6 statuses and 14 transitions")
    void testGetSummary() throws Exception {
        mockMvc.perform(get("/api/v1/support/lifecycle/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStatuses", is(6)))
                .andExpect(jsonPath("$.totalTransitions", is(14)))
                .andExpect(jsonPath("$.terminalStatuses", is(1)))
                .andExpect(jsonPath("$.securityInvariants", hasSize(greaterThanOrEqualTo(5))));
    }

    @Test
    @DisplayName("GET /api/v1/support/lifecycle/statuses returns list of statuses")
    void testGetStatuses() throws Exception {
        mockMvc.perform(get("/api/v1/support/lifecycle/statuses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].code", is("OPEN")))
                .andExpect(jsonPath("$[5].code", is("CLOSED")))
                .andExpect(jsonPath("$[5].isTerminal", is(true)));
    }

    @Test
    @DisplayName("GET /api/v1/support/lifecycle/statuses/{code} returns specific status")
    void testGetStatusByCode() throws Exception {
        mockMvc.perform(get("/api/v1/support/lifecycle/statuses/OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is("OPEN")))
                .andExpect(jsonPath("$.displayColor", is("#3B82F6")));
    }

    @Test
    @DisplayName("GET /api/v1/support/lifecycle/transitions returns list of 14 transitions")
    void testGetTransitions() throws Exception {
        mockMvc.perform(get("/api/v1/support/lifecycle/transitions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(14)))
                .andExpect(jsonPath("$[0].fromStatus", notNullValue()))
                .andExpect(jsonPath("$[0].toStatus", notNullValue()));
    }

    @Test
    @DisplayName("POST /api/v1/support/lifecycle/statuses creates new status")
    void testCreateStatus() throws Exception {
        CreateStatusDefinitionRequest request = CreateStatusDefinitionRequest.builder()
                .code("ESCALATED_L3")
                .name("Escalated to Tier 3")
                .description("Requires deep architecture investigation")
                .isTerminal(false)
                .displayColor("#d946ef")
                .rankOrder(7)
                .isActive(true)
                .changeReason("Unit test status creation")
                .build();

        mockMvc.perform(post("/api/v1/support/lifecycle/statuses")
                        .principal(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code", is("ESCALATED_L3")))
                .andExpect(jsonPath("$.rankOrder", is(7)));
    }

    @Test
    @DisplayName("POST /api/v1/support/lifecycle/transitions creates new transition")
    void testCreateTransition() throws Exception {
        CreateAllowedTransitionRequest request = CreateAllowedTransitionRequest.builder()
                .transitionKey("OPEN_TO_ESCALATED")
                .fromStatus("OPEN")
                .toStatus("WAITING_FOR_SUPPORT")
                .allowedRoles(List.of("ADMIN", "SUPER_ADMIN"))
                .requiresReason(true)
                .description("Triage escalation")
                .isActive(true)
                .changeReason("Unit test transition creation")
                .build();

        mockMvc.perform(post("/api/v1/support/lifecycle/transitions")
                        .principal(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transitionKey", is("OPEN_TO_ESCALATED")));
    }

    @Test
    @DisplayName("GET /api/v1/support/lifecycle/tickets/{reference}/available-transitions returns valid transitions")
    void testGetAvailableTransitionsForTicket() throws Exception {
        mockMvc.perform(get("/api/v1/support/lifecycle/tickets/HIRR-7K4P9X2M/available-transitions")
                        .principal(adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicReference", is("HIRR-7K4P9X2M")))
                .andExpect(jsonPath("$.currentStatus", is("OPEN")))
                .andExpect(jsonPath("$.availableTransitions", not(empty())));
    }

    @Test
    @DisplayName("POST /api/v1/support/lifecycle/tickets/{reference}/transitions executes status transition")
    void testTransitionTicket() throws Exception {
        TicketTransitionRequest request = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .expectedCurrentStatus("OPEN")
                .expectedVersion(0L)
                .build();

        mockMvc.perform(post("/api/v1/support/lifecycle/tickets/HIRR-7K4P9X2M/transitions")
                        .principal(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicReference", is("HIRR-7K4P9X2M")))
                .andExpect(jsonPath("$.previousStatus", is("OPEN")))
                .andExpect(jsonPath("$.newStatus", is("IN_PROGRESS")))
                .andExpect(jsonPath("$.version", is(1)));
    }
}


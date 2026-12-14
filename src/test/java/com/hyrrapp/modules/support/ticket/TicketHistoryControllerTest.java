package com.hyrrapp.modules.support.ticket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.controller.TicketHistoryController;
import com.hyrrapp.modules.support.ticket.history.dto.CreateResolutionRecordRequest;
import com.hyrrapp.modules.support.ticket.history.service.impl.TicketHistoryServiceImpl;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Ticket History and Resolution Controller Tests")
class TicketHistoryControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final TestingAuthenticationToken adminAuth =
            new TestingAuthenticationToken("admin.support@hyrrapp.com", "password", "ROLE_ADMIN", "ROLE_SUPPORT_AGENT");

    @BeforeEach
    void setUp() {
        SupportTicketService ticketService = org.mockito.Mockito.mock(SupportTicketService.class);
        TicketDto t1 = TicketDto.builder().id(101L).publicReference("HIRR-7K4P9X2M").requesterUserId(2L)
                .requesterEmail("candidate@hirrapp.com").status("OPEN").build();
        TicketDto t2 = TicketDto.builder().id(102L).publicReference("HIRR-1X9C4V3B").requesterUserId(2L)
                .requesterEmail("candidate@hirrapp.com").status("RESOLVED").build();
        org.mockito.Mockito.when(ticketService.getTicketByReference(
                org.mockito.ArgumentMatchers.eq("HIRR-7K4P9X2M"), org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyBoolean(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(t1);
        org.mockito.Mockito.when(ticketService.getTicketByReference(
                org.mockito.ArgumentMatchers.eq("HIRR-1X9C4V3B"), org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyBoolean(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(t2);

        TicketHistoryServiceImpl historyService = new TicketHistoryServiceImpl(ticketService);
        historyService.init();
        historyService.recordTicketCreated(t1, 2L, "candidate@hirrapp.com", "Candidate", "CUSTOMER");
        historyService.createOrUpdateResolution("HIRR-1X9C4V3B",
                CreateResolutionRecordRequest.builder()
                        .resolutionSummary("Initial resolution")
                        .resolutionCategory("ISSUE_RESOLVED")
                        .resolutionMethod("DIRECT_SUPPORT")
                        .build(),
                1L, "admin.support@hyrrapp.com", "Admin Support", true, "127.0.0.1");

        UserRepository userRepository = org.mockito.Mockito.mock(UserRepository.class);
        org.mockito.Mockito.when(userRepository.findByEmail("admin.support@hyrrapp.com"))
                .thenReturn(java.util.Optional.of(User.builder()
                        .id(1L).email("admin.support@hyrrapp.com").name("Admin Support")
                        .role(Role.ADMIN).active(true).build()));

        TicketHistoryController controller = new TicketHistoryController(historyService, userRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/history/summary returns catalog metrics and invariants")
    void testGetSummary() throws Exception {
        mockMvc.perform(get("/api/v1/support/history/summary").principal(adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activityTypes", hasSize(12)))
                .andExpect(jsonPath("$.resolutionCategories", hasSize(6)))
                .andExpect(jsonPath("$.resolutionMethods", hasSize(4)))
                .andExpect(jsonPath("$.securityInvariants", hasSize(greaterThanOrEqualTo(5))));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{reference}/history returns paginated history list")
    void testGetTicketHistory() throws Exception {
        mockMvc.perform(get("/api/v1/support/tickets/HIRR-7K4P9X2M/history")
                        .principal(adminAuth)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", notNullValue()))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{reference}/resolution returns latest resolution or 404")
    void testGetLatestResolution() throws Exception {
        mockMvc.perform(get("/api/v1/support/tickets/HIRR-1X9C4V3B/resolution")
                        .principal(adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicReference", is("HIRR-1X9C4V3B")))
                .andExpect(jsonPath("$.resolutionVersion", is(1)));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{reference}/resolutions returns all resolution revisions")
    void testGetResolutionsList() throws Exception {
        mockMvc.perform(get("/api/v1/support/tickets/HIRR-1X9C4V3B/resolutions")
                        .principal(adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{reference}/resolution records a new version of resolution")
    void testCreateResolution() throws Exception {
        CreateResolutionRecordRequest req = CreateResolutionRecordRequest.builder()
                .resolutionSummary("Production configuration was adjusted to allow verification bypass for trusted admin domain.")
                .resolutionCategory("CONFIGURATION_CORRECTED")
                .resolutionMethod("CONFIGURATION_CHANGE")
                .supportingEvidenceUrl("https://github.com/hyrrapp/config-repo/commit/abc817")
                .build();

        mockMvc.perform(post("/api/v1/support/tickets/HIRR-1X9C4V3B/resolution")
                        .principal(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicReference", is("HIRR-1X9C4V3B")))
                .andExpect(jsonPath("$.resolutionCategory", is("CONFIGURATION_CORRECTED")))
                .andExpect(jsonPath("$.resolutionVersion", greaterThanOrEqualTo(2)));
    }
}

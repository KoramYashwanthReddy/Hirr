package com.hyrrapp.modules.support.ticket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.ticket.controller.SupportTicketController;
import com.hyrrapp.modules.support.ticket.dto.*;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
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

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SupportTicketControllerTest {

    @Mock
    private SupportTicketService ticketService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private SupportTicketController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/summary returns 200 OK with summary KPIs")
    void testGetSummary() throws Exception {
        TicketSummaryDto summary = TicketSummaryDto.builder()
                .totalTickets(5)
                .openTickets(3)
                .resolvedTickets(2)
                .personalTickets(2)
                .companyTickets(3)
                .referenceCollisionCount(0)
                .referenceGenerationPolicy(Map.of("prefix", "HIRR-", "alphabet", "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"))
                .securityInvariants(List.of("Anti-IDOR Access Control"))
                .build();

        when(ticketService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/tickets/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTickets").value(5))
                .andExpect(jsonPath("$.openTickets").value(3))
                .andExpect(jsonPath("$.referenceCollisionCount").value(0))
                .andExpect(jsonPath("$.referenceGenerationPolicy.prefix").value("HIRR-"));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets returns 201 Created with generated ticket")
    void testCreateTicket() throws Exception {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Payment gateway webhook timeout")
                .description("Detailed description of payment failure issue.")
                .priority("HIGH")
                .channel("WEB_PORTAL")
                .build();

        TicketDto created = TicketDto.builder()
                .id(101L)
                .publicReference("HIRR-9K8J7H6G")
                .requesterUserId(2L)
                .requesterEmail("admin.support@hyrrapp.com")
                .requesterName("admin.support")
                .subject("Payment gateway webhook timeout")
                .description("Detailed description of payment failure issue.")
                .status("OPEN")
                .priority("HIGH")
                .channel("WEB_PORTAL")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .version(0L)
                .build();

        when(ticketService.createTicket(any(CreateTicketRequest.class), anyLong(), anyString(), anyString(), anyString()))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/support/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(101))
                .andExpect(jsonPath("$.publicReference").value("HIRR-9K8J7H6G"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{reference} returns 200 OK with ticket details")
    void testGetTicketByReference() throws Exception {
        TicketDto ticket = TicketDto.builder()
                .id(102L)
                .publicReference("HIRR-7K4P9X2M")
                .requesterUserId(2L)
                .requesterEmail("admin.support@hyrrapp.com")
                .subject("Billing signatory issue")
                .description("Encountering verification issue.")
                .status("OPEN")
                .priority("HIGH")
                .channel("WEB_PORTAL")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .version(0L)
                .build();

        when(ticketService.getTicketByReference(eq("HIRR-7K4P9X2M"), anyLong(), anyString(), anyBoolean(), anyString()))
                .thenReturn(ticket);

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-7K4P9X2M"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicReference").value("HIRR-7K4P9X2M"))
                .andExpect(jsonPath("$.subject").value("Billing signatory issue"));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets returns 200 OK with requester tickets page")
    void testGetRequesterTickets() throws Exception {
        TicketPageResponse<TicketDto> pageResponse = TicketPageResponse.<TicketDto>builder()
                .items(Collections.emptyList())
                .page(0)
                .size(10)
                .totalElements(0)
                .totalPages(1)
                .hasNext(false)
                .hasPrevious(false)
                .build();

        when(ticketService.getRequesterTickets(anyLong(), eq(0), eq(10), any()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/support/tickets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.page").value(0));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/agent returns 200 OK with agent scoped tickets")
    void testGetAgentTickets() throws Exception {
        TicketPageResponse<TicketDto> pageResponse = TicketPageResponse.<TicketDto>builder()
                .items(Collections.emptyList())
                .page(0)
                .size(10)
                .totalElements(0)
                .totalPages(1)
                .hasNext(false)
                .hasPrevious(false)
                .build();

        when(ticketService.getAgentTickets(anyLong(), anyString(), eq(0), eq(10), any(), any()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/support/tickets/agent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/audits returns 200 OK with audit trail")
    void testGetAudits() throws Exception {
        TicketAuditLogDto audit = TicketAuditLogDto.builder()
                .auditId("AUD-TCK-001")
                .ticketId(101L)
                .publicReference("HIRR-9K8J7H6G")
                .actorUserId(2L)
                .actorEmail("admin.support@hyrrapp.com")
                .action("TICKET_CREATED")
                .outcome("SUCCESS")
                .details("Ticket created")
                .clientIp("127.0.0.1")
                .timestamp(Instant.now())
                .build();

        when(ticketService.getAudits(any(), any())).thenReturn(List.of(audit));

        mockMvc.perform(get("/api/v1/support/tickets/audits"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].auditId").value("AUD-TCK-001"))
                .andExpect(jsonPath("$[0].action").value("TICKET_CREATED"));
    }
}


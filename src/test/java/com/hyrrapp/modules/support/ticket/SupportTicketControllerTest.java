package com.hyrrapp.modules.support.ticket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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

    @Mock
    private SupportSecurityEvaluator supportSecurity;

    @InjectMocks
    private SupportTicketController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        org.mockito.Mockito.lenient().when(userRepository.findByEmail("support@example.invalid")).thenReturn(Optional.of(User.builder()
                .id(2L).name("Support User").firstName("Support").lastName("User")
                .email("support@example.invalid").password("test-only").build()));
    }

    private UsernamePasswordAuthenticationToken authenticatedPrincipal() {
        return new UsernamePasswordAuthenticationToken("support@example.invalid", "test-only",
                List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")));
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
                        .principal(authenticatedPrincipal())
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

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-7K4P9X2M").principal(authenticatedPrincipal()))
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

        mockMvc.perform(get("/api/v1/support/tickets").principal(authenticatedPrincipal()))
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
        when(supportSecurity.resolveUserCompanyScope(2L)).thenReturn("GLOBAL");

        mockMvc.perform(get("/api/v1/support/tickets/agent").principal(authenticatedPrincipal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    @DisplayName("Agent ticket queue ignores forged global scope and uses assigned company")
    void agentQueueCannotExpandCompanyScopeFromRequestParameters() throws Exception {
        when(supportSecurity.resolveUserCompanyScope(2L)).thenReturn("COMPANY-ACME");
        when(ticketService.getAgentTickets(eq(2L), eq("COMPANY-ACME"), eq(0), eq(10), isNull(), eq("COMPANY-ACME")))
                .thenReturn(TicketPageResponse.<TicketDto>builder()
                        .items(Collections.emptyList()).page(0).size(10).totalElements(0).totalPages(0)
                        .hasNext(false).hasPrevious(false).build());

        mockMvc.perform(get("/api/v1/support/tickets/agent")
                        .principal(authenticatedPrincipal())
                        .param("agentScope", "GLOBAL")
                        .param("companyId", "COMPANY-OTHER"))
                .andExpect(status().isOk());

        verify(ticketService).getAgentTickets(2L, "COMPANY-ACME", 0, 10, null, "COMPANY-ACME");
    }

    @Test
    @DisplayName("Unresolved agent scope is denied and never falls back to a client supplied global scope")
    void unresolvedAgentScopeIsDeniedWithoutCallingQueueService() {
        when(supportSecurity.resolveUserCompanyScope(2L)).thenReturn(null);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> controller.getAgentTickets(0, 10, null,
                        "COMPANY-OTHER", "GLOBAL", authenticatedPrincipal()))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verifyNoInteractions(ticketService);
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

        when(supportSecurity.resolveUserCompanyScope(2L)).thenReturn("GLOBAL");
        when(ticketService.getAudits(null, null, "GLOBAL")).thenReturn(List.of(audit));

        var response = controller.getAudits(null, null, UserPrincipal.builder().id(2L).build());
        org.assertj.core.api.Assertions.assertThat(response.getStatusCode().value()).isEqualTo(200);
        org.assertj.core.api.Assertions.assertThat(response.getBody()).containsExactly(audit);
    }

    @Test
    @DisplayName("Paged ticket audit endpoint carries pagination metadata and verified tenant scope")
    void testGetAuditsPage() {
        TicketPageResponse<TicketAuditLogDto> page = TicketPageResponse.<TicketAuditLogDto>builder()
                .items(Collections.emptyList()).page(2).size(5).totalElements(12).totalPages(3)
                .hasNext(false).hasPrevious(true).build();
        when(supportSecurity.resolveUserCompanyScope(2L)).thenReturn("COMPANY-ACME");
        when(ticketService.getAuditsPage("TCK-1", 9L, "COMPANY-ACME", 2, 5)).thenReturn(page);

        var response = controller.getAuditsPage("TCK-1", 9L, 2, 5,
                UserPrincipal.builder().id(2L).build());

        org.assertj.core.api.Assertions.assertThat(response.getStatusCode().value()).isEqualTo(200);
        org.assertj.core.api.Assertions.assertThat(response.getBody()).isEqualTo(page);
        verify(ticketService).getAuditsPage("TCK-1", 9L, "COMPANY-ACME", 2, 5);
    }
}


package com.hyrrapp.modules.support.queue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.queue.controller.SupportQueueController;
import com.hyrrapp.modules.support.queue.controller.SupportRoutingController;
import com.hyrrapp.modules.support.queue.dto.*;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.queue.service.SupportRoutingService;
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
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("SupportQueueController & SupportRoutingController Integration Tests")
class SupportQueueAndRoutingControllerTest {

    private MockMvc mockMvcQueue;
    private MockMvc mockMvcRouting;
    private SupportQueueService supportQueueService;
    private SupportRoutingService supportRoutingService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        supportQueueService = Mockito.mock(SupportQueueService.class);
        supportRoutingService = Mockito.mock(SupportRoutingService.class);
        objectMapper = new ObjectMapper();

        mockMvcQueue = MockMvcBuilders.standaloneSetup(new SupportQueueController(supportQueueService)).build();
        mockMvcRouting = MockMvcBuilders.standaloneSetup(new SupportRoutingController(supportRoutingService)).build();

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "admin@hyrrapp.com",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("GET /api/v1/support/queues returns queue list")
    void testGetQueues() throws Exception {
        SupportQueueDto dto = new SupportQueueDto(
                "QUEUE-GENERAL-INTAKE", "General Intake", "Default queue", "GLOBAL",
                null, true, true, List.of("ALL"), List.of("ROLE_SUPPORT_AGENT"),
                3, 10, Instant.now(), Instant.now(), 1L
        );
        when(supportQueueService.getAllQueues(any(), any())).thenReturn(List.of(dto));

        mockMvcQueue.perform(get("/api/v1/support/queues"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].queueId").value("QUEUE-GENERAL-INTAKE"))
                .andExpect(jsonPath("$[0].name").value("General Intake"))
                .andExpect(jsonPath("$[0].default").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/support/queues creates queue successfully")
    void testCreateQueue() throws Exception {
        CreateSupportQueueRequest req = new CreateSupportQueueRequest();
        req.setQueueId("QUEUE-TEST");
        req.setName("Test Queue");
        req.setScopeType("GLOBAL");

        SupportQueueDto created = new SupportQueueDto(
                "QUEUE-TEST", "Test Queue", "", "GLOBAL",
                null, true, false, List.of("ALL"), List.of("ROLE_SUPPORT_AGENT"),
                0, 0, Instant.now(), Instant.now(), 1L
        );
        when(supportQueueService.createQueue(any(CreateSupportQueueRequest.class), anyLong())).thenReturn(created);

        mockMvcQueue.perform(post("/api/v1/support/queues")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.queueId").value("QUEUE-TEST"))
                .andExpect(jsonPath("$.name").value("Test Queue"));
    }

    @Test
    @DisplayName("GET /api/v1/support/routing-rules returns rule list")
    void testGetRoutingRules() throws Exception {
        RoutingRuleDto rule = new RoutingRuleDto(
                "RULE-CRITICAL-SEV1", "Critical Outages", "", 10, true, "GLOBAL", null,
                List.of(new RuleConditionDto("severity", "EQUALS", "SEV_1")),
                "QUEUE-VIP-HIGH-IMPACT", true, Instant.now(), Instant.now(), 1L
        );
        when(supportRoutingService.getAllRules(any(), any())).thenReturn(List.of(rule));

        mockMvcRouting.perform(get("/api/v1/support/routing-rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ruleId").value("RULE-CRITICAL-SEV1"))
                .andExpect(jsonPath("$[0].evaluationPriority").value(10));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{ticketReference}/reroute triggers manual reroute")
    void testManualRerouteEndpoint() throws Exception {
        ManualRerouteRequest req = new ManualRerouteRequest("QUEUE-BILLING-FINANCE", "Customer question about invoices");
        RoutingDecisionDto decision = new RoutingDecisionDto(
                "ROUT-1", "HIRR-ABC12345", "QUEUE-GENERAL-INTAKE", "QUEUE-BILLING-FINANCE",
                "MANUAL_ASSIGNMENT", "MANUAL", "Customer question about invoices",
                100L, "admin@hyrrapp.com", Instant.now()
        );
        when(supportRoutingService.manualRerouteTicket(eq("HIRR-ABC12345"), any(ManualRerouteRequest.class), anyLong(), anyString()))
                .thenReturn(decision);

        mockMvcRouting.perform(post("/api/v1/support/tickets/HIRR-ABC12345/reroute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketReference").value("HIRR-ABC12345"))
                .andExpect(jsonPath("$.destinationQueueId").value("QUEUE-BILLING-FINANCE"))
                .andExpect(jsonPath("$.routingType").value("MANUAL"));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{ticketReference}/routing-history returns audit records")
    void testGetRoutingHistory() throws Exception {
        RoutingDecisionDto decision = new RoutingDecisionDto(
                "ROUT-1", "HIRR-ABC12345", "QUEUE-GENERAL-INTAKE", "QUEUE-BILLING-FINANCE",
                "MANUAL_ASSIGNMENT", "MANUAL", "Customer question about invoices",
                100L, "admin@hyrrapp.com", Instant.now()
        );
        when(supportRoutingService.getTicketRoutingHistory("HIRR-ABC12345")).thenReturn(List.of(decision));

        mockMvcRouting.perform(get("/api/v1/support/tickets/HIRR-ABC12345/routing-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ticketReference").value("HIRR-ABC12345"))
                .andExpect(jsonPath("$[0].sourceQueueId").value("QUEUE-GENERAL-INTAKE"))
                .andExpect(jsonPath("$[0].destinationQueueId").value("QUEUE-BILLING-FINANCE"));
    }
}


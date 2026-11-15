package com.hyrrapp.modules.support.queue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.queue.dto.ManualRerouteRequest;
import com.hyrrapp.modules.support.queue.dto.RoutingDecisionDto;
import com.hyrrapp.modules.support.queue.dto.RoutingRuleDto;
import com.hyrrapp.modules.support.queue.service.impl.SupportQueueServiceImpl;
import com.hyrrapp.modules.support.queue.service.impl.SupportRoutingServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@DisplayName("SupportRoutingService Tests - Deterministic Rule Evaluation & Routing Execution")
class SupportRoutingServiceTest {

    private SupportQueueServiceImpl queueService;
    private SupportRoutingServiceImpl routingService;
    private TicketHistoryService ticketHistoryService;
    private SupportTicketService supportTicketService;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper();
        queueService = new SupportQueueServiceImpl(mapper);
        queueService.init();

        ticketHistoryService = Mockito.mock(TicketHistoryService.class);
        supportTicketService = Mockito.mock(SupportTicketService.class);

        routingService = new SupportRoutingServiceImpl(mapper, queueService, ticketHistoryService, supportTicketService);
        routingService.init();
    }

    @Test
    @DisplayName("Should load routing rules sorted by evaluationPriority")
    void testRuleInitializationAndOrdering() {
        List<RoutingRuleDto> rules = routingService.getAllRules(null, true);
        assertNotNull(rules);
        assertFalse(rules.isEmpty());

        for (int i = 0; i < rules.size() - 1; i++) {
            assertTrue(rules.get(i).getEvaluationPriority() <= rules.get(i + 1).getEvaluationPriority(),
                    "Rules must be strictly sorted in ascending evaluation priority");
        }
    }

    @Test
    @DisplayName("Should route critical SEV-1 ticket to VIP High Impact queue by precedence")
    void testRouteCriticalSev1() {
        TicketDto ticket = TicketDto.builder()
                .id(1L)
                .publicReference("HIRR-TEST101")
                .severity("SEV_1")
                .priority("CRITICAL")
                .categoryCode("SYSTEM_OUTAGE")
                .requesterUserId(50L)
                .requesterEmail("user@example.com")
                .build();

        RoutingDecisionDto decision = routingService.evaluateAndRouteTicket(ticket, false, null, null, null);
        assertNotNull(decision);
        assertEquals("QUEUE-VIP-HIGH-IMPACT", decision.getDestinationQueueId());
        assertEquals("RULE-CRITICAL-SEV1", decision.getAppliedRuleId());
        assertEquals("AUTOMATIC", decision.getRoutingType());
        assertEquals("QUEUE-VIP-HIGH-IMPACT", ticket.getAssignedQueueId());
    }

    @Test
    @DisplayName("Should route enterprise company ticket to company-specific queue")
    void testRouteCompanyEnterpriseQueue() {
        TicketDto ticket = TicketDto.builder()
                .id(2L)
                .publicReference("HIRR-TEST102")
                .companyId("COMP-ACME-CORP")
                .severity("SEV_3")
                .priority("MEDIUM")
                .categoryCode("GENERAL")
                .requesterUserId(51L)
                .build();

        RoutingDecisionDto decision = routingService.evaluateAndRouteTicket(ticket, false, null, null, null);
        assertNotNull(decision);
        assertEquals("QUEUE-ENTERPRISE-ACME", decision.getDestinationQueueId());
        assertEquals("RULE-ENTERPRISE-ACME", decision.getAppliedRuleId());
        assertEquals("QUEUE-ENTERPRISE-ACME", ticket.getAssignedQueueId());
    }

    @Test
    @DisplayName("Should route billing tickets to Billing & Finance queue")
    void testRouteBillingCategory() {
        TicketDto ticket = TicketDto.builder()
                .id(3L)
                .publicReference("HIRR-TEST103")
                .categoryCode("BILLING")
                .severity("SEV_3")
                .priority("MEDIUM")
                .requesterUserId(52L)
                .build();

        RoutingDecisionDto decision = routingService.evaluateAndRouteTicket(ticket, false, null, null, null);
        assertNotNull(decision);
        assertEquals("QUEUE-BILLING-FINANCE", decision.getDestinationQueueId());
        assertEquals("RULE-BILLING-CATEGORY", decision.getAppliedRuleId());
        assertEquals("QUEUE-BILLING-FINANCE", ticket.getAssignedQueueId());
    }

    @Test
    @DisplayName("Should route technical defect tickets to Technical Escalations queue")
    void testRouteTechDefects() {
        TicketDto ticket = TicketDto.builder()
                .id(4L)
                .publicReference("HIRR-TEST104")
                .categoryCode("BUG_DEFECT")
                .severity("SEV_3")
                .priority("LOW")
                .requesterUserId(53L)
                .build();

        RoutingDecisionDto decision = routingService.evaluateAndRouteTicket(ticket, false, null, null, null);
        assertNotNull(decision);
        assertEquals("QUEUE-TECHNICAL-ESCALATIONS", decision.getDestinationQueueId());
        assertEquals("RULE-TECH-DEFECTS", decision.getAppliedRuleId());
        assertEquals("QUEUE-TECHNICAL-ESCALATIONS", ticket.getAssignedQueueId());
    }

    @Test
    @DisplayName("Should fallback to General Intake queue when no rule conditions match")
    void testFallbackRouting() {
        TicketDto ticket = TicketDto.builder()
                .id(5L)
                .publicReference("HIRR-TEST105")
                .categoryCode("RANDOM_UNMATCHED")
                .severity("SEV_4")
                .priority("LOW")
                .requesterUserId(54L)
                .build();

        RoutingDecisionDto decision = routingService.evaluateAndRouteTicket(ticket, false, null, null, null);
        assertNotNull(decision);
        assertEquals("QUEUE-GENERAL-INTAKE", decision.getDestinationQueueId());
        assertEquals("RULE-DEFAULT-FALLBACK", decision.getAppliedRuleId());
        assertEquals("QUEUE-GENERAL-INTAKE", ticket.getAssignedQueueId());
    }

    @Test
    @DisplayName("Should execute authorized manual reroute and record routing history")
    void testManualReroute() {
        TicketDto ticket = TicketDto.builder()
                .id(6L)
                .publicReference("HIRR-TEST106")
                .assignedQueueId("QUEUE-GENERAL-INTAKE")
                .assignedQueueName("General Intake & Triage")
                .categoryCode("GENERAL")
                .requesterUserId(55L)
                .build();

        when(supportTicketService.findTicketByReference("HIRR-TEST106")).thenReturn(Optional.of(ticket));

        ManualRerouteRequest req = new ManualRerouteRequest("QUEUE-BILLING-FINANCE", "Customer mentioned invoice discrepancy in description");
        RoutingDecisionDto decision = routingService.manualRerouteTicket("HIRR-TEST106", req, 101L, "agent@hyrrapp.com");

        assertNotNull(decision);
        assertEquals("QUEUE-BILLING-FINANCE", decision.getDestinationQueueId());
        assertEquals("QUEUE-GENERAL-INTAKE", decision.getSourceQueueId());
        assertEquals("MANUAL", decision.getRoutingType());
        assertEquals("QUEUE-BILLING-FINANCE", ticket.getAssignedQueueId());

        List<RoutingDecisionDto> history = routingService.getTicketRoutingHistory("HIRR-TEST106");
        assertEquals(1, history.size());
        assertEquals("MANUAL", history.get(0).getRoutingType());
    }

    @Test
    @DisplayName("Should block manual rerouting to tenant-restricted queue when ticket company mismatches")
    void testTenantBoundaryManualRerouteBlock() {
        TicketDto ticket = TicketDto.builder()
                .id(7L)
                .publicReference("HIRR-TEST107")
                .companyId("COMP-OTHER")
                .assignedQueueId("QUEUE-GENERAL-INTAKE")
                .build();

        when(supportTicketService.findTicketByReference("HIRR-TEST107")).thenReturn(Optional.of(ticket));

        ManualRerouteRequest req = new ManualRerouteRequest("QUEUE-ENTERPRISE-ACME", "Illegal cross-tenant reroute attempt");
        assertThrows(SecurityException.class, () ->
                routingService.manualRerouteTicket("HIRR-TEST107", req, 101L, "agent@hyrrapp.com"));
    }
}


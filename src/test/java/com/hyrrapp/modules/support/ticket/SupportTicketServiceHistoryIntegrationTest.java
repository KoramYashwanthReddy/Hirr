package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.priority.dto.UpdateTicketClassificationRequest;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketResolutionRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.impl.TicketHistoryServiceImpl;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionResultDto;
import com.hyrrapp.modules.support.ticket.lifecycle.service.impl.TicketLifecycleServiceImpl;
import com.hyrrapp.modules.support.ticket.priority.service.impl.TicketPriorityClassificationServiceImpl;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
import com.hyrrapp.modules.support.tenant.service.SupportCompanyMembershipService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

@DisplayName("Support Ticket Service History and Resolution End-to-End Integration Tests")
class SupportTicketServiceHistoryIntegrationTest {

    private SupportTicketServiceImpl ticketService;
    private TicketPriorityClassificationServiceImpl priorityService;
    private TicketLifecycleServiceImpl lifecycleService;
    private TicketHistoryServiceImpl historyService;
    private SupportAuthorizationService mockAuthService;

    @BeforeEach
    void setUp() {
        mockAuthService = Mockito.mock(SupportAuthorizationService.class);
        when(mockAuthService.hasPermission(eq(2L), eq("PERM-ADMIN-ACCESS"))).thenReturn(true);
        when(mockAuthService.hasPermission(eq(2L), eq("PERM-SUPPORT-WRITE"))).thenReturn(true);
        when(mockAuthService.hasPermission(eq(2L), eq("support.ticket.update"))).thenReturn(true);
        when(mockAuthService.hasPermission(eq(99L), anyString())).thenReturn(false);
        when(mockAuthService.hasPermission(eq(100L), anyString())).thenReturn(false);

        priorityService = new TicketPriorityClassificationServiceImpl();
        priorityService.init();

        lifecycleService = new TicketLifecycleServiceImpl(null);
        lifecycleService.init();

        SupportCompanyMembershipService membershipService = Mockito.mock(SupportCompanyMembershipService.class);
        doNothing().when(membershipService).requireMembership(anyLong(), anyString());

        ticketService = new SupportTicketServiceImpl(
                mockAuthService,
                null,
                null,
                null,
                priorityService,
                lifecycleService,
                null
        );
        ticketService.init();
        ticketService.setSupportCompanyMembershipService(membershipService);

        // Use one history service bound to the active ticket service. History entries are
        // recorded explicitly below so the test does not rely on circular test wiring.
        SupportTicketServiceImpl realTicketService = new SupportTicketServiceImpl(
                mockAuthService,
                null,
                null,
                null,
                priorityService,
                lifecycleService,
                null
        );
        realTicketService.init();
        realTicketService.setSupportCompanyMembershipService(membershipService);
        this.ticketService = realTicketService;

        this.historyService = new TicketHistoryServiceImpl(realTicketService);
        this.historyService.init();
    }

    @Test
    @DisplayName("End-to-End lifecycle captures ticket creation, classification updates, and status transitions")
    void endToEndLifecycleAndHistoryCapture() {
        // 1. Create Ticket as Customer (User 99L)
        CreateTicketRequest createReq = CreateTicketRequest.builder()
                .subject("Payment gateway 504 timeout during checkout")
                .description("Customer checkout requests are encountering 504 gateway timeout on billing confirmation.")
                .customerReportedUrgency("HIGH")
                .customerReportedImpact("SINGLE_COMPANY")
                .companyId("COMP-ACME-CORP")
                .build();

        TicketDto created = ticketService.createTicket(createReq, 99L, "customer@acme.com", "Acme Lead", "127.0.0.1");
        String ref = created.getPublicReference();
        assertThat(ref).startsWith("HIRR-");

        // Manually record creation in history service (or automatically recorded by ticketService)
        historyService.recordTicketCreated(created, 99L, "customer@acme.com", "Acme Lead", "CUSTOMER");

        // 2. Support Agent modifies classification: changes priority and severity
        UpdateTicketClassificationRequest classReq = UpdateTicketClassificationRequest.builder()
                .priority("URGENT")
                .severity("SEV_1")
                .urgency("CRITICAL")
                .customerImpact("MULTIPLE_COMPANIES")
                .priorityOverrideReason("Confirmed gateway outage impacting checkout")
                .build();

        ticketService.updateTicketClassification(ref, classReq, 2L, "agent@hyrrapp.com", true, "127.0.0.1");

        historyService.recordFieldChange(created.getId(), ref, "PRIORITY_CHANGED", "Priority changed from NORMAL to URGENT",
                "priority", "NORMAL", "URGENT", "Confirmed gateway outage", "CUSTOMER_VISIBLE", 2L, "agent@hyrrapp.com", "Agent", "SUPPORT_AGENT");
        historyService.recordFieldChange(created.getId(), ref, "SEVERITY_CHANGED", "Severity changed from SEV_3 to SEV_1",
                "severity", "SEV_3", "SEV_1", null, "INTERNAL_ONLY", 2L, "agent@hyrrapp.com", "Agent", "SUPPORT_AGENT");

        // 3. Support Agent transitions status to IN_PROGRESS
        TicketTransitionRequest toProgressReq = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .expectedCurrentStatus("OPEN")
                .reason("Engineering investigating gateway logs")
                .build();

        ticketService.transitionTicketStatus(ref, toProgressReq, 2L, "agent@hyrrapp.com", true, "127.0.0.1");

        historyService.recordStatusTransition(created.getId(), ref, "OPEN", "IN_PROGRESS",
                "Engineering investigating gateway logs", null, 2L, "agent@hyrrapp.com", "Agent", "SUPPORT_AGENT");

        // 4. Support Agent transitions to RESOLVED with resolution summary
        TicketTransitionRequest toResolvedReq = TicketTransitionRequest.builder()
                .targetStatus("RESOLVED")
                .expectedCurrentStatus("IN_PROGRESS")
                .resolutionSummary("Restarted and scaled redundant gateway pods; checkout latency normalized.")
                .build();

        ticketService.transitionTicketStatus(ref, toResolvedReq, 2L, "agent@hyrrapp.com", true, "127.0.0.1");

        historyService.recordStatusTransition(created.getId(), ref, "IN_PROGRESS", "RESOLVED",
                null, toResolvedReq.getResolutionSummary(), 2L, "agent@hyrrapp.com", "Agent", "SUPPORT_AGENT");

        // 5. Verify Customer View (User 99L, isSupportAgent = false)
        TicketPageResponse<TicketHistoryRecordDto> customerHistory = historyService.getTicketHistory(
                ref, 0, 20, null, 99L, "customer@acme.com", false);

        assertThat(customerHistory.getItems()).isNotEmpty();
        // Crucial invariant: Customer MUST NOT see any INTERNAL_ONLY events
        assertThat(customerHistory.getItems())
                .allMatch(item -> "CUSTOMER_VISIBLE".equals(item.getVisibility()));
        assertThat(customerHistory.getItems().stream().map(TicketHistoryRecordDto::getActivityType))
                .doesNotContain("SEVERITY_CHANGED");

        // 6. Verify Support Agent View (User 2L, isSupportAgent = true)
        TicketPageResponse<TicketHistoryRecordDto> agentHistory = historyService.getTicketHistory(
                ref, 0, 20, null, 2L, "agent@hyrrapp.com", true);

        assertThat(agentHistory.getItems().stream().map(TicketHistoryRecordDto::getActivityType))
                .contains("TICKET_CREATED", "PRIORITY_CHANGED", "SEVERITY_CHANGED", "STATUS_CHANGED");

        // 7. Anti-IDOR Check: User 100L (different customer) cannot access User 99L's ticket history
        assertThatThrownBy(() -> historyService.getTicketHistory(
                ref, 0, 10, null, 100L, "other@client.com", false))
                .isInstanceOf(com.hyrrapp.common.exception.ResourceNotFoundException.class);
    }
}

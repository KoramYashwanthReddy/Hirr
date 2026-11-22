package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.tenant.service.SupportCompanyMembershipService;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketAuditLogDto;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.priority.dto.UpdateTicketClassificationRequest;
import com.hyrrapp.modules.support.ticket.priority.service.impl.TicketPriorityClassificationServiceImpl;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doNothing;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;

import static org.junit.jupiter.api.Assertions.*;

class SupportTicketServicePriorityTest {

    private SupportTicketServiceImpl ticketService;
    private TicketPriorityClassificationServiceImpl priorityClassificationService;

    @BeforeEach
    void setUp() {
        priorityClassificationService = new TicketPriorityClassificationServiceImpl();
        priorityClassificationService.init();

        SupportAuthorizationService authorizationService = mock(SupportAuthorizationService.class);
        SupportCompanyMembershipService membershipService = mock(SupportCompanyMembershipService.class);
        doNothing().when(membershipService).requireMembership(anyLong(), anyString());
        when(authorizationService.hasPermission(1L, "support.ticket.update")).thenReturn(true);
        when(authorizationService.hasPermission(1L, "PERM-ADMIN-ACCESS")).thenReturn(true);
        ticketService = new SupportTicketServiceImpl(authorizationService, mock(SupportTeamService.class),
                null, null, priorityClassificationService);
        ticketService.setSupportCompanyMembershipService(membershipService);
        ticketService.init();
    }

    @Test
    @DisplayName("Ticket creation by customer records reported urgency and impact with deterministic recommendation")
    void testCustomerTicketCreationWithReportedImpactAndUrgency() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Billing invoice discrepancy for company account")
                .description("Invoices do not reflect the annual discount agreed in enterprise agreement.")
                .companyId("COMP-ACME-CORP")
                .customerReportedUrgency("HIGH")
                .customerReportedImpact("SINGLE_COMPANY")
                .priority("NORMAL")
                .build();

        TicketDto created = ticketService.createTicket(request, 10L, "customer@acme.com", "John Doe", "127.0.0.1");

        assertNotNull(created);
        assertEquals("HIGH", created.getCustomerReportedUrgency());
        assertEquals("SINGLE_COMPANY", created.getCustomerReportedImpact());
        assertEquals("NORMAL", created.getPriority());
        assertEquals("SEV_3", created.getSeverity()); // Customer defaults to SEV_3
        assertEquals("HIGH", created.getUrgency()); // Adopted from reported urgency
        assertEquals("SINGLE_COMPANY", created.getCustomerImpact()); // Adopted from reported impact

        // SEV_3 + HIGH urgency evaluates to NORMAL recommendation
        assertEquals("NORMAL", created.getRecommendedPriority());
    }

    @Test
    @DisplayName("Customer attempting to set authoritative CRITICAL priority is rejected")
    void testCustomerSubmittingCriticalPriority_IsRejected() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Urgent account access request")
                .description("Need immediate access to production candidate database.")
                .priority("CRITICAL")
                .customerReportedUrgency("CRITICAL")
                .customerReportedImpact("INDIVIDUAL_USER")
                .build();

        assertThrows(BadRequestException.class, () ->
                ticketService.createTicket(request, 10L, "customer@acme.com", "John Doe", "127.0.0.1"));
    }

    @Test
    @DisplayName("Customer attempting to set authoritative defect severity is rejected")
    void testCustomerSubmittingSeverity_IsRejected() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Candidate parsing error")
                .description("Encountered parsing timeout on large PDF resume attachment.")
                .severity("SEV_1")
                .priority("NORMAL")
                .build();

        assertThrows(BadRequestException.class, () ->
                ticketService.createTicket(request, 10L, "customer@acme.com", "John Doe", "127.0.0.1"));
    }

    @Test
    @DisplayName("Customer reporting SINGLE_COMPANY impact without company scope is rejected")
    void testCustomerReportingCompanyImpactWithoutScope_IsRejected() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("General account inquiry")
                .description("Question regarding account settings and notification preferences.")
                .companyId(null) // Personal user
                .customerReportedImpact("SINGLE_COMPANY")
                .customerReportedUrgency("MEDIUM")
                .build();

        assertThrows(BadRequestException.class, () ->
                ticketService.createTicket(request, 10L, "personal@user.com", "Jane Doe", "127.0.0.1"));
    }

    @Test
    @DisplayName("Authorized support agent can update ticket classification and record audit trail")
    void testAgentUpdateTicketClassification() {
        CreateTicketRequest createReq = CreateTicketRequest.builder()
                .subject("API gateway 502 bad gateway error on job sync")
                .description("Synchronizing external ATS requisitions fails intermittently with 502 error.")
                .priority("NORMAL")
                .build();

        TicketDto created = ticketService.createTicket(createReq, 20L, "dev@acme.com", "Dev Lead", "127.0.0.1");

        UpdateTicketClassificationRequest updateReq = UpdateTicketClassificationRequest.builder()
                .severity("SEV_2")
                .urgency("HIGH")
                .customerImpact("MULTIPLE_COMPANIES")
                .priority("URGENT")
                .priorityOverrideReason("Confirmed systemic ATS connector degradation affecting multiple enterprise clients")
                .build();

        TicketDto updated = ticketService.updateTicketClassification(
                created.getPublicReference(), updateReq, 1L, "admin@hyrrapp.com", true, "10.0.0.1");

        assertEquals("SEV_2", updated.getSeverity());
        assertEquals("HIGH", updated.getUrgency());
        assertEquals("MULTIPLE_COMPANIES", updated.getCustomerImpact());
        assertEquals("URGENT", updated.getPriority());
        assertEquals("URGENT", updated.getRecommendedPriority());
        assertEquals("Confirmed systemic ATS connector degradation affecting multiple enterprise clients", updated.getPriorityOverrideReason());
        assertEquals(1L, updated.getVersion());

        // Verify audit record
        List<TicketAuditLogDto> audits = ticketService.getAudits(created.getPublicReference(), null);
        assertFalse(audits.isEmpty());
        assertTrue(audits.stream().anyMatch(a -> "TICKET_CLASSIFICATION_UPDATED".equals(a.getAction())));
    }

    @Test
    @DisplayName("Non-support agent updating ticket classification throws AccessDeniedException")
    void testNonAgentUpdatingClassification_IsDenied() {
        CreateTicketRequest createReq = CreateTicketRequest.builder()
                .subject("General password question")
                .description("How do I update password length requirements for my team?")
                .build();

        TicketDto created = ticketService.createTicket(createReq, 30L, "user@test.com", "User", "127.0.0.1");

        UpdateTicketClassificationRequest updateReq = UpdateTicketClassificationRequest.builder()
                .priority("HIGH")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                ticketService.updateTicketClassification(
                        created.getPublicReference(), updateReq, 30L, "user@test.com", false, "127.0.0.1"));
    }
}


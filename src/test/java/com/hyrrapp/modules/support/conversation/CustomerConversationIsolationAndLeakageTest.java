package com.hyrrapp.modules.support.conversation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.service.impl.SupportConversationServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class CustomerConversationIsolationAndLeakageTest {

    private ObjectMapper objectMapper;
    private SupportTicketService ticketService;
    private TicketHistoryService ticketHistoryService;
    private SupportConversationServiceImpl conversationService;

    private TicketDto customerTicket;
    private TicketDto acmeEnterpriseTicket;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        ticketService = Mockito.mock(SupportTicketService.class);
        ticketHistoryService = Mockito.mock(TicketHistoryService.class);

        conversationService = new SupportConversationServiceImpl(objectMapper, ticketService, ticketHistoryService);
        conversationService.init();

        customerTicket = TicketDto.builder()
                .id(100L)
                .publicReference("HIRR-1X9C4V3B")
                .requesterUserId(2L)
                .requesterEmail("candidate@hirrapp.com")
                .companyId("GLOBAL")
                .build();

        acmeEnterpriseTicket = TicketDto.builder()
                .id(200L)
                .publicReference("HIRR-2Y8D5W4C")
                .requesterUserId(3L)
                .requesterEmail("acme.recruiter@acmecorp.com")
                .companyId("COMP-ACME-CORP")
                .build();

        when(ticketService.findTicketByReference("HIRR-1X9C4V3B")).thenReturn(Optional.of(customerTicket));
        when(ticketService.findTicketByReference("HIRR-2Y8D5W4C")).thenReturn(Optional.of(acmeEnterpriseTicket));
    }

    @Test
    @DisplayName("Internal notes from Module 34 are NEVER returned in customer conversation messages")
    void testStrictInternalNoteSeparation() {
        SupportMessagePageResponse response = conversationService.getConversationMessages(
                "HIRR-1X9C4V3B", 0, 50, 2L, "candidate@hirrapp.com", false, "GLOBAL");

        assertNotNull(response);
        for (SupportMessageDto msg : response.getMessages()) {
            assertEquals("PUBLIC", msg.getVisibility(), "Customer-facing messages must have visibility=PUBLIC");
            assertNotEquals("INTERNAL_ONLY", msg.getVisibility());
            assertNotEquals("DISCUSSION_REPLY", msg.getSenderType());
            assertFalse(msg.getContent().contains("AWS Secrets Manager"), "Must never leak internal notes");
        }
    }

    @Test
    @DisplayName("Customer A cannot access Customer B's conversation (IDOR prevention)")
    void testAntiIdorProtection() {
        // Customer 999 attempts to access Ticket owned by Customer 2
        assertThrows(ResourceNotFoundException.class, () ->
                conversationService.getConversationMessages("HIRR-1X9C4V3B", 0, 20, 999L, "attacker@evil.com", false, "GLOBAL"));

        assertThrows(ResourceNotFoundException.class, () ->
                conversationService.postMessage("HIRR-1X9C4V3B", new CreateSupportMessageRequest("Malicious injection"),
                        999L, "attacker@evil.com", "Attacker", "ROLE_USER", false, "GLOBAL"));
    }

    @Test
    @DisplayName("Support agent restricted to another tenant cannot access dedicated Acme ticket conversation")
    void testCrossTenantIsolation() {
        // Agent with scope COMP-OTHER-CORP attempts to access COMP-ACME-CORP ticket
        assertThrows(ResourceNotFoundException.class, () ->
                conversationService.getConversationMessages("HIRR-2Y8D5W4C", 0, 20, 105L, "other.agent@other.com", true, "COMP-OTHER-CORP"));

        assertThrows(ResourceNotFoundException.class, () ->
                conversationService.postMessage("HIRR-2Y8D5W4C", new CreateSupportMessageRequest("Cross tenant reply"),
                        105L, "other.agent@other.com", "Other Agent", "ROLE_SUPPORT_AGENT", true, "COMP-OTHER-CORP"));
    }
}


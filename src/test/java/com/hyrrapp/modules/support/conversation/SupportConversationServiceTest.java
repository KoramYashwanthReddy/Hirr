package com.hyrrapp.modules.support.conversation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportConversationDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.service.impl.SupportConversationServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SupportConversationServiceTest {

    private ObjectMapper objectMapper;
    private SupportTicketService ticketService;
    private TicketHistoryService ticketHistoryService;
    private SupportConversationServiceImpl conversationService;

    private TicketDto standardTicket;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        ticketService = Mockito.mock(SupportTicketService.class);
        ticketHistoryService = Mockito.mock(TicketHistoryService.class);

        conversationService = new SupportConversationServiceImpl(objectMapper, ticketService, ticketHistoryService);
        conversationService.init();

        standardTicket = TicketDto.builder()
                .id(100L)
                .publicReference("HIRR-1X9C4V3B")
                .requesterUserId(2L)
                .requesterEmail("candidate@hirrapp.com")
                .requesterName("Jane Candidate")
                .companyId("GLOBAL")
                .subject("Google OAuth SSO failure")
                .build();

        when(ticketService.findTicketByReference("HIRR-1X9C4V3B")).thenReturn(Optional.of(standardTicket));
    }

    @Test
    @DisplayName("Initializes conversation from catalog and loads existing messages")
    void testInitialCatalogLoading() {
        SupportConversationDto conv = conversationService.getConversationByReference(
                "HIRR-1X9C4V3B", 2L, "candidate@hirrapp.com", false, "GLOBAL");

        assertNotNull(conv);
        assertEquals("CONV-HIRR-1X9C4V3B", conv.getConversationId());
        assertTrue(conv.getMessageCount() >= 3);
    }

    @Test
    @DisplayName("Authorized customer posts a new message with CUSTOMER senderType")
    void testCustomerPostMessage() {
        CreateSupportMessageRequest req = new CreateSupportMessageRequest("I am following up on my previous query.");
        SupportMessageDto posted = conversationService.postMessage(
                "HIRR-1X9C4V3B", req, 2L, "candidate@hirrapp.com", "Jane Candidate", "ROLE_USER", false, "GLOBAL");

        assertNotNull(posted);
        assertEquals("CUSTOMER", posted.getSenderType());
        assertEquals("PUBLIC", posted.getVisibility());
        assertEquals("I am following up on my previous query.", posted.getContent());
        assertFalse(posted.isEdited());

        // Verifies audit timeline activity event recorded
        verify(ticketHistoryService).recordActivity(any());
    }

    @Test
    @DisplayName("Authorized support agent replies to customer with AGENT senderType")
    void testAgentPostReply() {
        CreateSupportMessageRequest req = new CreateSupportMessageRequest("We have applied the patch to your tenant.");
        SupportMessageDto posted = conversationService.postMessage(
                "HIRR-1X9C4V3B", req, 101L, "agent@hyrrapp.com", "Sarah Agent", "ROLE_SUPPORT_AGENT", true, "GLOBAL");

        assertNotNull(posted);
        assertEquals("AGENT", posted.getSenderType());
        assertEquals("PUBLIC", posted.getVisibility());
        assertEquals("We have applied the patch to your tenant.", posted.getContent());

        verify(ticketHistoryService).recordActivity(any());
    }

    @Test
    @DisplayName("Prevents posting blank message and rejects messages exceeding 5000 characters")
    void testMessageValidation() {
        assertThrows(BadRequestException.class, () ->
                conversationService.postMessage("HIRR-1X9C4V3B", new CreateSupportMessageRequest("   "), 2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL"));

        String tooLong = "A".repeat(5001);
        assertThrows(BadRequestException.class, () ->
                conversationService.postMessage("HIRR-1X9C4V3B", new CreateSupportMessageRequest(tooLong), 2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL"));
    }

    @Test
    @DisplayName("Client idempotency key prevents duplicate message creation")
    void testMessageIdempotency() {
        String idemKey = "IDEM-TEST-12345";
        CreateSupportMessageRequest req = new CreateSupportMessageRequest("Single delivery guarantee", idemKey);

        SupportMessageDto first = conversationService.postMessage(
                "HIRR-1X9C4V3B", req, 2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL");
        SupportMessageDto duplicate = conversationService.postMessage(
                "HIRR-1X9C4V3B", req, 2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL");

        assertEquals(first.getMessageId(), duplicate.getMessageId());
    }

    @Test
    @DisplayName("Original author can edit their own message; non-author edit is rejected")
    void testMessageEditingPolicy() {
        CreateSupportMessageRequest req = new CreateSupportMessageRequest("Original text before edit");
        SupportMessageDto posted = conversationService.postMessage(
                "HIRR-1X9C4V3B", req, 2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL");

        // Original author edits
        Mockito.clearInvocations(ticketHistoryService);
        SupportMessageDto edited = conversationService.editMessage(
                "HIRR-1X9C4V3B", posted.getMessageId(), "Updated corrected text", 2L, false);

        assertTrue(edited.isEdited());
        assertEquals("Updated corrected text", edited.getContent());
        assertNotNull(edited.getEditedAt());
        var auditCaptor = forClass(TicketHistoryRecordDto.class);
        verify(ticketHistoryService).recordActivity(auditCaptor.capture());
        TicketHistoryRecordDto audit = auditCaptor.getValue();
        assertEquals("CONVERSATION_MESSAGE_EDITED", audit.getActivityType());
        assertEquals("INTERNAL_ONLY", audit.getVisibility());
        assertEquals(100L, audit.getTicketId());
        assertEquals(2L, audit.getActorUserId());
        assertTrue(audit.getPreviousValue().startsWith("sha256:"));
        assertTrue(audit.getNewValue().startsWith("sha256:"));
        assertNotEquals(audit.getPreviousValue(), audit.getNewValue());
        assertFalse(audit.getDescription().contains("Original text before edit"));
        assertFalse(audit.getDescription().contains("Updated corrected text"));

        // Non-author staff with ticket access attempts to edit
        assertThrows(AccessDeniedException.class, () ->
                conversationService.editMessage("HIRR-1X9C4V3B", posted.getMessageId(), "Malicious overwrite", 101L, true));

        // Unauthorized caller with no ticket access receives ResourceNotFoundException (anti-IDOR)
        assertThrows(ResourceNotFoundException.class, () ->
                conversationService.editMessage("HIRR-1X9C4V3B", posted.getMessageId(), "Malicious overwrite", 999L, false));
    }

    @Test
    @DisplayName("Messages are retrieved in stable deterministic chronological order with bounded pagination")
    void testDeterministicOrderedPagination() {
        SupportMessagePageResponse response = conversationService.getConversationMessages(
                "HIRR-1X9C4V3B", 0, 20, 2L, "candidate@hirrapp.com", false, "GLOBAL");

        assertNotNull(response);
        assertTrue(response.getMessages().size() >= 3);

        // Verify order: each message createdAt >= previous
        for (int i = 0; i < response.getMessages().size() - 1; i++) {
            SupportMessageDto current = response.getMessages().get(i);
            SupportMessageDto next = response.getMessages().get(i + 1);
            assertTrue(current.getCreatedAt().compareTo(next.getCreatedAt()) <= 0);
        }
    }
}

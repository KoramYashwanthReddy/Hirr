package com.hyrrapp.modules.support.notes;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.notes.dto.CreateInternalNoteRequest;
import com.hyrrapp.modules.support.notes.dto.InternalNoteDto;
import com.hyrrapp.modules.support.notes.dto.InternalNotesSummaryDto;
import com.hyrrapp.modules.support.notes.service.impl.SupportInternalNoteServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class SupportInternalNoteServiceTest {

    private ObjectMapper objectMapper;
    private SupportTicketService ticketService;
    private TicketHistoryService ticketHistoryService;
    private SupportInternalNoteServiceImpl noteService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        ticketService = Mockito.mock(SupportTicketService.class);
        ticketHistoryService = Mockito.mock(TicketHistoryService.class);
        noteService = new SupportInternalNoteServiceImpl(objectMapper, ticketService, ticketHistoryService);

        TicketDto testTicket = TicketDto.builder()
                .id(100L)
                .publicReference("HIRR-TEST-001")
                .subject("Database replica lagging")
                .companyId("COMP-ACME-CORP")
                .build();

        TicketDto globalTicket = TicketDto.builder()
                .id(200L)
                .publicReference("HIRR-GLOBAL-001")
                .subject("Global Platform Incident")
                .companyId("GLOBAL")
                .build();

        when(ticketService.findTicketByReference(eq("HIRR-TEST-001"))).thenReturn(Optional.of(testTicket));
        when(ticketService.findTicketByReference(eq("HIRR-GLOBAL-001"))).thenReturn(Optional.of(globalTicket));
    }

    @Test
    @DisplayName("Successfully create top-level internal note by authorized agent")
    void testCreateInternalNoteSuccess() {
        CreateInternalNoteRequest req = CreateInternalNoteRequest.builder()
                .content("Investigated read replica lag in us-east-1. Wal sender process restarting.")
                .build();

        InternalNoteDto note = noteService.createInternalNote(
                "HIRR-TEST-001",
                req,
                101L,
                "sarah.agent@hyrrapp.com",
                "Sarah Agent",
                "ROLE_SUPPORT_AGENT",
                "COMP-ACME-CORP");

        assertNotNull(note);
        assertNotNull(note.getId());
        assertNotNull(note.getNoteId());
        assertEquals("HIRR-TEST-001", note.getTicketReference());
        assertEquals("Investigated read replica lag in us-east-1. Wal sender process restarting.", note.getContent());
        assertEquals("NOTE", note.getNoteType());
        assertNull(note.getParentNoteId());
        assertEquals("INTERNAL_ONLY", note.getVisibility());
        assertEquals(0, note.getReplyCount());
    }

    @Test
    @DisplayName("Successfully reply to an internal note creating threaded private discussion")
    void testReplyToInternalNoteSuccess() {
        CreateInternalNoteRequest parentReq = CreateInternalNoteRequest.builder()
                .content("Initial root cause assessment completed.")
                .build();

        InternalNoteDto parent = noteService.createInternalNote(
                "HIRR-TEST-001",
                parentReq,
                101L,
                "sarah.agent@hyrrapp.com",
                "Sarah Agent",
                "ROLE_SUPPORT_AGENT",
                "COMP-ACME-CORP");

        CreateInternalNoteRequest replyReq = CreateInternalNoteRequest.builder()
                .content("Confirmed, IOPS throttled on gp3 volume. Increasing throughput to 500 MB/s.")
                .build();

        InternalNoteDto reply = noteService.replyToInternalNote(
                "HIRR-TEST-001",
                parent.getId(),
                replyReq,
                102L,
                "alex.lead@hyrrapp.com",
                "Alex Lead",
                "ROLE_SUPPORT_SPECIALIST",
                "COMP-ACME-CORP");

        assertNotNull(reply);
        assertEquals("DISCUSSION_REPLY", reply.getNoteType());
        assertEquals(parent.getId(), reply.getParentNoteId());
        assertEquals("INTERNAL_ONLY", reply.getVisibility());

        // Check parent replies updated
        InternalNoteDto fetchedParent = noteService.getInternalNoteById(
                "HIRR-TEST-001", parent.getId(), 101L, "agent@hyrrapp.com", true, "COMP-ACME-CORP");
        assertEquals(1, fetchedParent.getReplyCount());
        assertEquals(1, fetchedParent.getReplies().size());
        assertEquals(reply.getId(), fetchedParent.getReplies().get(0).getId());
    }

    @Test
    @DisplayName("Reject multi-level nested replies to preserve flat 1-level discussion hierarchy")
    void testRejectNestedReplyToReply() {
        InternalNoteDto parent = noteService.createInternalNote(
                "HIRR-TEST-001",
                CreateInternalNoteRequest.builder().content("Root note").build(),
                101L, "agent@hyrrapp.com", "Sarah Agent", "ROLE_SUPPORT_AGENT", "COMP-ACME-CORP");

        InternalNoteDto reply1 = noteService.replyToInternalNote(
                "HIRR-TEST-001",
                parent.getId(),
                CreateInternalNoteRequest.builder().content("First reply").build(),
                102L, "lead@hyrrapp.com", "Alex Lead", "ROLE_SUPPORT_SPECIALIST", "COMP-ACME-CORP");

        // Attempting to reply to reply1 must throw BadRequestException
        assertThrows(BadRequestException.class, () ->
                noteService.replyToInternalNote(
                        "HIRR-TEST-001",
                        reply1.getId(),
                        CreateInternalNoteRequest.builder().content("Nested reply to reply").build(),
                        103L, "manager@hyrrapp.com", "David Manager", "ROLE_SUPPORT_MANAGER", "COMP-ACME-CORP"));
    }

    @Test
    @DisplayName("Reject blank or whitespace-only internal note content")
    void testRejectBlankContent() {
        CreateInternalNoteRequest blankReq = CreateInternalNoteRequest.builder().content("   ").build();
        assertThrows(BadRequestException.class, () ->
                noteService.createInternalNote(
                        "HIRR-TEST-001", blankReq, 101L, "agent@hyrrapp.com", "Sarah Agent", "ROLE_SUPPORT_AGENT", "COMP-ACME-CORP"));
    }

    @Test
    @DisplayName("Reject caller lacking support staff role")
    void testRejectNonSupportCaller() {
        CreateInternalNoteRequest req = CreateInternalNoteRequest.builder().content("Attempt from candidate").build();
        assertThrows(AccessDeniedException.class, () ->
                noteService.createInternalNote(
                        "HIRR-TEST-001", req, 4L, "user@candidate.com", "John Doe", "ROLE_USER", "COMP-ACME-CORP"));
    }

    @Test
    @DisplayName("Tenant isolation: reject agent whose company scope does not match ticket")
    void testTenantIsolationMismatch() {
        CreateInternalNoteRequest req = CreateInternalNoteRequest.builder().content("Note for different tenant").build();
        assertThrows(AccessDeniedException.class, () ->
                noteService.createInternalNote(
                        "HIRR-TEST-001", req, 105L, "tenant.agent@othercorp.com", "Other Agent", "ROLE_SUPPORT_AGENT", "COMP-OTHER-CORP"));
    }

    @Test
    @DisplayName("Global agent can access tickets across any company")
    void testGlobalAgentCrossTenantAccess() {
        CreateInternalNoteRequest req = CreateInternalNoteRequest.builder().content("Global agent triage note").build();
        InternalNoteDto note = noteService.createInternalNote(
                "HIRR-TEST-001", req, 101L, "agent@hyrrapp.com", "Sarah Agent", "ROLE_SUPPORT_AGENT", "GLOBAL");

        assertNotNull(note);
        assertEquals("HIRR-TEST-001", note.getTicketReference());
    }

    @Test
    @DisplayName("Get internal notes summary calculates total notes and replies accurately")
    void testInternalNotesSummary() {
        InternalNoteDto n1 = noteService.createInternalNote(
                "HIRR-TEST-001",
                CreateInternalNoteRequest.builder().content("Top note 1").build(),
                101L, "agent@hyrrapp.com", "Sarah Agent", "ROLE_SUPPORT_AGENT", "GLOBAL");

        noteService.replyToInternalNote(
                "HIRR-TEST-001",
                n1.getId(),
                CreateInternalNoteRequest.builder().content("Reply 1.1").build(),
                102L, "lead@hyrrapp.com", "Alex Lead", "ROLE_SUPPORT_SPECIALIST", "GLOBAL");

        noteService.replyToInternalNote(
                "HIRR-TEST-001",
                n1.getId(),
                CreateInternalNoteRequest.builder().content("Reply 1.2").build(),
                103L, "manager@hyrrapp.com", "David Manager", "ROLE_SUPPORT_MANAGER", "GLOBAL");

        InternalNoteDto n2 = noteService.createInternalNote(
                "HIRR-TEST-001",
                CreateInternalNoteRequest.builder().content("Top note 2").build(),
                101L, "agent@hyrrapp.com", "Sarah Agent", "ROLE_SUPPORT_AGENT", "GLOBAL");

        InternalNotesSummaryDto summary = noteService.getInternalNotesSummary(
                "HIRR-TEST-001", 101L, "agent@hyrrapp.com", true, "GLOBAL");

        assertNotNull(summary);
        assertEquals(2, summary.getTotalNotes());
        assertEquals(2, summary.getTotalReplies());
        assertEquals(2, summary.getNotes().size());
    }
}

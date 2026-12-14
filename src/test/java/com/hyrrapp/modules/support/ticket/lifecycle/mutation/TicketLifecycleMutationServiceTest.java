package com.hyrrapp.modules.support.ticket.lifecycle.mutation;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketResolutionRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto.*;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.service.impl.TicketLifecycleMutationServiceImpl;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketLifecycleMutationServiceTest {

    @Mock
    private SupportTicketService supportTicketService;

    @Mock
    private TicketHistoryService ticketHistoryService;

    private TicketLifecycleMutationServiceImpl mutationService;

    private TicketDto sampleResolvedTicket;
    private TicketDto sampleOpenTicket;

    @BeforeEach
    void setUp() {
        mutationService = new TicketLifecycleMutationServiceImpl(supportTicketService, ticketHistoryService);

        sampleResolvedTicket = TicketDto.builder()
                .id(101L)
                .publicReference("HIRR-RES01")
                .requesterUserId(10L)
                .requesterEmail("candidate@test.com")
                .requesterName("Alice Candidate")
                .subject("Login verification delay")
                .status("RESOLVED")
                .resolutionSummary("SMS gateway routing updated")
                .version(3L)
                .createdAt(Instant.now().minusSeconds(7200))
                .updatedAt(Instant.now().minusSeconds(1800))
                .build();

        sampleOpenTicket = TicketDto.builder()
                .id(102L)
                .publicReference("HIRR-OPN01")
                .requesterUserId(10L)
                .requesterEmail("candidate@test.com")
                .requesterName("Alice Candidate")
                .subject("Need billing clarification")
                .status("OPEN")
                .version(1L)
                .createdAt(Instant.now().minusSeconds(3600))
                .updatedAt(Instant.now().minusSeconds(3600))
                .build();
    }

    @Test
    @DisplayName("Lifecycle Options returns correct eligibility flags for RESOLVED ticket")
    void testGetLifecycleOptions_ResolvedTicket() {
        when(supportTicketService.getTicketByReference("HIRR-RES01", 10L, null, false, null))
                .thenReturn(sampleResolvedTicket);

        CustomerLifecycleOptionsDto options = mutationService.getLifecycleOptions("HIRR-RES01", 10L, false);

        assertNotNull(options);
        assertEquals("HIRR-RES01", options.getPublicReference());
        assertEquals("RESOLVED", options.getCurrentStatus());
        assertTrue(options.isCanReopen());
        assertTrue(options.isCanConfirmResolution());
        assertFalse(options.isCanCancel());
    }

    @Test
    @DisplayName("Authorized customer successfully reopens RESOLVED ticket")
    void testReopenTicket_Success() {
        when(supportTicketService.getTicketByReference(eq("HIRR-RES01"), eq(10L), any(), eq(false), any()))
                .thenReturn(sampleResolvedTicket);

        TicketReopenRequest req = TicketReopenRequest.builder()
                .reason("The SMS code still arrives after 15 minutes timeout.")
                .expectedVersion(3L)
                .build();

        TicketDto reopened = mutationService.reopenTicket("HIRR-RES01", req, 10L, "candidate@test.com", "Alice", false, "127.0.0.1");

        assertNotNull(reopened);
        verify(supportTicketService).transitionTicketStatus(eq("HIRR-RES01"), any(), eq(10L), eq("candidate@test.com"), eq(false), eq("127.0.0.1"));
        verify(ticketHistoryService).recordFieldChange(eq(101L), eq("HIRR-RES01"), eq("TICKET_REOPENED"), anyString(), eq("status"), eq("RESOLVED"), eq("IN_PROGRESS"), anyString(), eq("CUSTOMER_VISIBLE"), eq(10L), any(), any(), eq("CUSTOMER"));
    }

    @Test
    @DisplayName("Unauthorized customer cannot reopen another user's ticket")
    void testReopenTicket_ForbiddenForOtherUser() {
        when(supportTicketService.getTicketByReference(eq("HIRR-RES01"), eq(999L), any(), eq(false), any()))
                .thenReturn(sampleResolvedTicket);

        TicketReopenRequest req = TicketReopenRequest.builder()
                .reason("Attempting to reopen someone else's ticket.")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                mutationService.reopenTicket("HIRR-RES01", req, 999L, "attacker@test.com", "Attacker", false, "127.0.0.1")
        );
    }

    @Test
    @DisplayName("Cancellation transitions OPEN ticket to CANCELLED and records audit")
    void testCancelTicket_Success() {
        when(supportTicketService.getTicketByReference(eq("HIRR-OPN01"), eq(10L), any(), eq(false), any()))
                .thenReturn(sampleOpenTicket);

        TicketCancelRequest req = TicketCancelRequest.builder()
                .reason("Problem solved by myself after restarting the browser.")
                .build();

        TicketDto cancelled = mutationService.cancelTicket("HIRR-OPN01", req, 10L, "candidate@test.com", "Alice", false, "127.0.0.1");

        assertNotNull(cancelled);
        verify(supportTicketService).transitionTicketStatus(eq("HIRR-OPN01"), any(), eq(10L), any(), eq(false), any());
        verify(ticketHistoryService).recordFieldChange(eq(102L), eq("HIRR-OPN01"), eq("TICKET_CANCELLED"), anyString(), eq("status"), eq("OPEN"), eq("CANCELLED"), anyString(), eq("CUSTOMER_VISIBLE"), eq(10L), any(), any(), eq("CUSTOMER"));
    }

    @Test
    @DisplayName("Cancellation is rejected when ticket is in terminal or resolved state")
    void testCancelTicket_RejectedWhenResolved() {
        when(supportTicketService.getTicketByReference(eq("HIRR-RES01"), eq(10L), any(), eq(false), any()))
                .thenReturn(sampleResolvedTicket);

        TicketCancelRequest req = TicketCancelRequest.builder()
                .reason("Trying to cancel an already resolved ticket.")
                .build();

        assertThrows(BadRequestException.class, () ->
                mutationService.cancelTicket("HIRR-RES01", req, 10L, "candidate@test.com", "Alice", false, "127.0.0.1")
        );
    }

    @Test
    @DisplayName("Structured follow-up is submitted and recorded without creating duplicate ticket")
    void testSubmitFollowUp_Success() {
        when(supportTicketService.getTicketByReference(eq("HIRR-OPN01"), eq(10L), any(), eq(false), any()))
                .thenReturn(sampleOpenTicket);

        TicketFollowUpRequest req = TicketFollowUpRequest.builder()
                .message("Additional context: This occurs specifically on Chrome 124 on macOS.")
                .build();

        TicketFollowUpRecordDto followUp = mutationService.submitFollowUp("HIRR-OPN01", req, 10L, "candidate@test.com", "Alice", false, "127.0.0.1");

        assertNotNull(followUp);
        assertEquals("HIRR-OPN01", followUp.getPublicReference());
        assertEquals("Additional context: This occurs specifically on Chrome 124 on macOS.", followUp.getMessage());
        verify(ticketHistoryService).recordFieldChange(eq(102L), eq("HIRR-OPN01"), eq("FOLLOW_UP_SUBMITTED"), anyString(), eq("followUp"), isNull(), anyString(), anyString(), eq("CUSTOMER_VISIBLE"), eq(10L), any(), any(), eq("CUSTOMER"));
    }

    @Test
    @DisplayName("Resolution confirmation with CONFIRMED_RESOLVED transitions ticket to CLOSED")
    void testConfirmResolution_ConfirmedResolved() {
        when(supportTicketService.getTicketByReference(eq("HIRR-RES01"), eq(10L), any(), eq(false), any()))
                .thenReturn(sampleResolvedTicket);
        when(ticketHistoryService.getLatestResolution(eq("HIRR-RES01"), eq(10L), any(), eq(false)))
                .thenReturn(Optional.of(TicketResolutionRecordDto.builder().resolutionId("RES-101").build()));

        ResolutionConfirmationRequest req = ResolutionConfirmationRequest.builder()
                .outcome("CONFIRMED_RESOLVED")
                .explanation("Everything is functioning as expected now.")
                .build();

        ResolutionConfirmationRecordDto confirmation = mutationService.confirmResolution("HIRR-RES01", req, 10L, "candidate@test.com", "Alice", false, "127.0.0.1");

        assertNotNull(confirmation);
        assertEquals("CONFIRMED_RESOLVED", confirmation.getOutcome());
        verify(supportTicketService).transitionTicketStatus(eq("HIRR-RES01"), argThat(r -> "CLOSED".equals(r.getTargetStatus())), eq(10L), any(), eq(false), any());
        verify(ticketHistoryService).recordFieldChange(eq(101L), eq("HIRR-RES01"), eq("RESOLUTION_CONFIRMED"), anyString(), eq("resolutionConfirmation"), eq("RESOLVED"), eq("CONFIRMED_RESOLVED"), any(), eq("CUSTOMER_VISIBLE"), eq(10L), any(), any(), eq("CUSTOMER"));
    }

    @Test
    @DisplayName("Resolution confirmation with NOT_RESOLVED transitions ticket to IN_PROGRESS")
    void testConfirmResolution_NotResolved() {
        when(supportTicketService.getTicketByReference(eq("HIRR-RES01"), eq(10L), any(), eq(false), any()))
                .thenReturn(sampleResolvedTicket);

        ResolutionConfirmationRequest req = ResolutionConfirmationRequest.builder()
                .outcome("NOT_RESOLVED")
                .explanation("The error returned again after 10 minutes.")
                .build();

        ResolutionConfirmationRecordDto confirmation = mutationService.confirmResolution("HIRR-RES01", req, 10L, "candidate@test.com", "Alice", false, "127.0.0.1");

        assertNotNull(confirmation);
        assertEquals("NOT_RESOLVED", confirmation.getOutcome());
        verify(supportTicketService).transitionTicketStatus(eq("HIRR-RES01"), argThat(r -> "IN_PROGRESS".equals(r.getTargetStatus())), eq(10L), any(), eq(false), any());
        verify(ticketHistoryService).recordFieldChange(eq(101L), eq("HIRR-RES01"), eq("RESOLUTION_REJECTED"), anyString(), eq("resolutionConfirmation"), eq("RESOLVED"), eq("NOT_RESOLVED"), anyString(), eq("CUSTOMER_VISIBLE"), eq(10L), any(), any(), eq("CUSTOMER"));
    }
}


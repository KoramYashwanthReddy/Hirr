package com.hyrrapp.modules.support.assignment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.assignment.dto.*;
import com.hyrrapp.modules.support.assignment.service.impl.SupportAssignmentServiceImpl;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.queue.service.SupportRoutingService;
import com.hyrrapp.modules.support.queue.service.impl.SupportQueueServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@DisplayName("SupportAssignmentService Tests - Agent Ownership, Transfer & Handoffs")
class SupportAssignmentServiceTest {

    private SupportAssignmentServiceImpl assignmentService;
    private SupportTicketService ticketService;
    private SupportQueueServiceImpl queueService;
    private SupportRoutingService routingService;
    private TicketHistoryService ticketHistoryService;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper();
        ticketService = Mockito.mock(SupportTicketService.class);
        queueService = new SupportQueueServiceImpl(mapper);
        queueService.init();
        routingService = Mockito.mock(SupportRoutingService.class);
        ticketHistoryService = Mockito.mock(TicketHistoryService.class);

        assignmentService = new SupportAssignmentServiceImpl(
                mapper, ticketService, queueService, routingService, ticketHistoryService
        );
        assignmentService.init();
    }

    @Test
    @DisplayName("Should assign an eligible agent to a ticket and record ownership history")
    void testAssignTicketSuccess() {
        TicketDto ticket = TicketDto.builder()
                .id(1L)
                .publicReference("HIRR-TCK-001")
                .subject("Login issue")
                .assignedQueueId("QUEUE-GENERAL-INTAKE")
                .assignedQueueName("General Intake & Triage")
                .status("OPEN")
                .version(1L)
                .build();

        when(ticketService.findTicketByReference("HIRR-TCK-001")).thenReturn(Optional.of(ticket));

        AssignTicketRequest req = new AssignTicketRequest(101L, "Assigning to Sarah Agent for triage", 1L);
        CurrentAssignmentDto assignment = assignmentService.assignTicket("HIRR-TCK-001", req, 100L, "admin@hyrrapp.com");

        assertNotNull(assignment);
        assertEquals(101L, assignment.getAssignedAgentId());
        assertEquals("Sarah Agent", assignment.getAssignedAgentName());
        assertEquals(2L, assignment.getVersion());

        List<TicketOwnershipRecordDto> history = assignmentService.getOwnershipHistory("HIRR-TCK-001");
        assertEquals(1, history.size());
        assertEquals("ASSIGN", history.get(0).getOperationType());
        assertEquals(101L, history.get(0).getNewAgentId());
    }

    @Test
    @DisplayName("Should reject assignment if target agent is not authorized for the ticket's queue")
    void testAssignAgentQueueMismatchRejected() {
        // Ticket is in Account Verification queue
        TicketDto ticket = TicketDto.builder()
                .id(2L)
                .publicReference("HIRR-TCK-002")
                .assignedQueueId("QUEUE-ACCOUNT-VERIFICATION")
                .status("OPEN")
                .version(1L)
                .build();

        when(ticketService.findTicketByReference("HIRR-TCK-002")).thenReturn(Optional.of(ticket));

        // Agent 102 (Bob Billing) is only in BILLING-FINANCE and GENERAL-INTAKE
        AssignTicketRequest req = new AssignTicketRequest(102L, "Incorrect queue assignment attempt", 1L);

        assertThrows(AccessDeniedException.class, () ->
                assignmentService.assignTicket("HIRR-TCK-002", req, 100L, "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Should reject assignment when expected version does not match (concurrency collision)")
    void testAssignConcurrencyConflict() {
        TicketDto ticket = TicketDto.builder()
                .id(3L)
                .publicReference("HIRR-TCK-003")
                .assignedQueueId("QUEUE-GENERAL-INTAKE")
                .version(5L)
                .build();

        when(ticketService.findTicketByReference("HIRR-TCK-003")).thenReturn(Optional.of(ticket));

        AssignTicketRequest req = new AssignTicketRequest(101L, "Stale assign", 4L); // Expected 4, actual 5

        assertThrows(IllegalStateException.class, () ->
                assignmentService.assignTicket("HIRR-TCK-003", req, 100L, "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Should transfer ticket within same queue successfully")
    void testTransferSameQueue() {
        TicketDto ticket = TicketDto.builder()
                .id(4L)
                .publicReference("HIRR-TCK-004")
                .assignedQueueId("QUEUE-GENERAL-INTAKE")
                .assignedAgentId(101L)
                .assignedAgentName("Sarah Agent")
                .version(2L)
                .build();

        when(ticketService.findTicketByReference("HIRR-TCK-004")).thenReturn(Optional.of(ticket));

        // Transfer from Sarah (101) to Bob (102) in General Intake
        TransferTicketRequest req = new TransferTicketRequest(
                102L, null, "Handoff to finance colleague", "Customer questions pricing", 2L
        );

        CurrentAssignmentDto assignment = assignmentService.transferTicket("HIRR-TCK-004", req, 101L, "agent@hyrrapp.com");

        assertNotNull(assignment);
        assertEquals(102L, assignment.getAssignedAgentId());
        assertEquals("QUEUE-GENERAL-INTAKE", assignment.getAssignedQueueId());
        assertEquals(3L, assignment.getVersion());

        List<TicketOwnershipRecordDto> history = assignmentService.getOwnershipHistory("HIRR-TCK-004");
        assertEquals(1, history.size());
        assertEquals("TRANSFER_SAME_QUEUE", history.get(0).getOperationType());
        assertEquals(101L, history.get(0).getPreviousAgentId());
        assertEquals(102L, history.get(0).getNewAgentId());
    }

    @Test
    @DisplayName("Should transfer ticket across queues with destination queue and membership validation")
    void testTransferCrossQueue() {
        TicketDto ticket = TicketDto.builder()
                .id(5L)
                .publicReference("HIRR-TCK-005")
                .assignedQueueId("QUEUE-GENERAL-INTAKE")
                .assignedAgentId(101L)
                .assignedAgentName("Sarah Agent")
                .version(1L)
                .build();

        when(ticketService.findTicketByReference("HIRR-TCK-005")).thenReturn(Optional.of(ticket));

        // Cross-queue transfer to QUEUE-ACCOUNT-VERIFICATION with agent 103 (Alice Security)
        TransferTicketRequest req = new TransferTicketRequest(
                103L, "QUEUE-ACCOUNT-VERIFICATION", "Identity verification challenge required",
                "User reported account takeover attempt", 1L
        );

        CurrentAssignmentDto assignment = assignmentService.transferTicket("HIRR-TCK-005", req, 101L, "agent@hyrrapp.com");

        assertNotNull(assignment);
        assertEquals(103L, assignment.getAssignedAgentId());
        assertEquals("QUEUE-ACCOUNT-VERIFICATION", assignment.getAssignedQueueId());
        assertEquals(2L, assignment.getVersion());

        List<TicketOwnershipRecordDto> history = assignmentService.getOwnershipHistory("HIRR-TCK-005");
        assertEquals(1, history.size());
        assertEquals("TRANSFER_CROSS_QUEUE", history.get(0).getOperationType());
        assertEquals("QUEUE-GENERAL-INTAKE", history.get(0).getPreviousQueueId());
        assertEquals("QUEUE-ACCOUNT-VERIFICATION", history.get(0).getNewQueueId());
    }

    @Test
    @DisplayName("Should unassign ticket with explicit reason")
    void testUnassignTicket() {
        TicketDto ticket = TicketDto.builder()
                .id(6L)
                .publicReference("HIRR-TCK-006")
                .assignedQueueId("QUEUE-GENERAL-INTAKE")
                .assignedAgentId(101L)
                .assignedAgentName("Sarah Agent")
                .version(3L)
                .build();

        when(ticketService.findTicketByReference("HIRR-TCK-006")).thenReturn(Optional.of(ticket));

        UnassignTicketRequest req = new UnassignTicketRequest("Agent on leave, returning to general pool", 3L);
        CurrentAssignmentDto assignment = assignmentService.unassignTicket("HIRR-TCK-006", req, 104L, "lead.agent@hyrrapp.com");

        assertNotNull(assignment);
        assertNull(assignment.getAssignedAgentId());
        assertNull(assignment.getAssignedAgentName());
        assertEquals(4L, assignment.getVersion());

        List<TicketOwnershipRecordDto> history = assignmentService.getOwnershipHistory("HIRR-TCK-006");
        assertEquals(1, history.size());
        assertEquals("UNASSIGN", history.get(0).getOperationType());
        assertEquals(101L, history.get(0).getPreviousAgentId());
        assertNull(history.get(0).getNewAgentId());
    }

    @Test
    @DisplayName("Should filter eligible agents by permitted queue and tenant company scope")
    void testGetEligibleAgents() {
        // General Intake queue
        List<EligibleAgentDto> generalAgents = assignmentService.getEligibleAgents("QUEUE-GENERAL-INTAKE", "GLOBAL");
        assertTrue(generalAgents.stream().anyMatch(a -> a.getUserId().equals(101L)));
        assertTrue(generalAgents.stream().anyMatch(a -> a.getUserId().equals(102L)));
        assertTrue(generalAgents.stream().anyMatch(a -> a.getUserId().equals(104L)));

        // Verification queue
        List<EligibleAgentDto> secAgents = assignmentService.getEligibleAgents("QUEUE-ACCOUNT-VERIFICATION", "GLOBAL");
        assertTrue(secAgents.stream().anyMatch(a -> a.getUserId().equals(103L)));
        assertFalse(secAgents.stream().anyMatch(a -> a.getUserId().equals(102L))); // Bob is not in verification queue
    }
}


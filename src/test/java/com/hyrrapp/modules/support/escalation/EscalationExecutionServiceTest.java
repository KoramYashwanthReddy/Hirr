package com.hyrrapp.modules.support.escalation;

import com.hyrrapp.modules.support.assignment.dto.CurrentAssignmentDto;
import com.hyrrapp.modules.support.assignment.dto.TransferTicketRequest;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.escalation.dto.*;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.escalation.service.EscalationPolicyService;
import com.hyrrapp.modules.support.escalation.service.impl.EscalationExecutionServiceImpl;
import com.hyrrapp.modules.support.escalation.service.impl.EscalationPolicyServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@DisplayName("Module 49: Escalation Execution Engine - Workflow, Ownership Transfer & Progression")
class EscalationExecutionServiceTest {

    private EscalationPolicyService policyService;
    private SupportAssignmentService assignmentService;
    private SupportTicketService ticketService;
    private EscalationExecutionService executionService;

    @BeforeEach
    void setUp() {
        policyService = new EscalationPolicyServiceImpl();
        ((EscalationPolicyServiceImpl) policyService).init();

        assignmentService = Mockito.mock(SupportAssignmentService.class);
        ticketService = Mockito.mock(SupportTicketService.class);

        executionService = new EscalationExecutionServiceImpl(policyService, assignmentService, ticketService);
    }

    @Test
    @DisplayName("EXE-01: Trigger escalation moves ticket to initial level and transfers ownership")
    void testTriggerEscalationInitialLevel() {
        String ticketRef = "HIRR-TEST-9901";
        TicketDto ticket = TicketDto.builder()
                .publicReference(ticketRef)
                .priority("CRITICAL")
                .severity("SEV1")
                .status("IN_PROGRESS")
                .companyId("COMP-101")
                .build();

        when(ticketService.findTicketByReference(ticketRef)).thenReturn(Optional.of(ticket));
        when(assignmentService.getCurrentAssignment(ticketRef)).thenReturn(new CurrentAssignmentDto(
                ticketRef,
                10L,
                "Agent Joe",
                "joe@hyrrapp.com",
                "Q-INITIAL",
                "Initial Queue",
                Instant.now(),
                1L
        ));

        TriggerEscalationRequest request = TriggerEscalationRequest.builder()
                .ticketReference(ticketRef)
                .triggerType(EscalationTriggerType.SLA_FIRST_RESPONSE_BREACH)
                .reason("First-response SLA breached by 45 minutes")
                .triggerEventId("BRCH-FR-101")
                .build();

        EscalationInstanceDto instance = executionService.triggerEscalation(request, "SYSTEM", "ENGINE");
        assertNotNull(instance);
        assertEquals(1, instance.getCurrentLevelNumber());
        assertEquals(EscalationState.AWAITING_ACKNOWLEDGEMENT, instance.getStatus());
        assertEquals(EscalationTargetType.TEAM, instance.getCurrentTargetType());
        assertEquals("TEAM-TIER-2-TECH", instance.getCurrentTargetId());
        assertEquals("10", instance.getPreviousAssigneeId());

        // Verify history recorded
        List<EscalationHistoryDto> history = executionService.getEscalationHistory(instance.getId());
        assertFalse(history.isEmpty());
        assertTrue(history.stream().anyMatch(h -> h.getActionType() == EscalationActionType.TRIGGERED));
        assertTrue(history.stream().anyMatch(h -> h.getActionType() == EscalationActionType.OWNERSHIP_TRANSFERRED));
    }

    @Test
    @DisplayName("EXE-02: Idempotent trigger prevents duplicate escalation instances for same trigger event")
    void testIdempotentTrigger() {
        String ticketRef = "HIRR-TEST-9902";
        TicketDto ticket = TicketDto.builder()
                .publicReference(ticketRef)
                .priority("HIGH")
                .severity("SEV2")
                .status("IN_PROGRESS")
                .build();

        when(ticketService.findTicketByReference(ticketRef)).thenReturn(Optional.of(ticket));

        TriggerEscalationRequest req1 = TriggerEscalationRequest.builder()
                .ticketReference(ticketRef)
                .triggerType(EscalationTriggerType.SLA_RESOLUTION_BREACH)
                .reason("Resolution SLA breached")
                .triggerEventId("BRCH-RES-9902")
                .build();

        EscalationInstanceDto instance1 = executionService.triggerEscalation(req1, "SYSTEM", "ENGINE");
        EscalationInstanceDto instance2 = executionService.triggerEscalation(req1, "SYSTEM", "ENGINE");

        assertSame(instance1, instance2, "Subsequent trigger with same event ID must return existing instance");
    }

    @Test
    @DisplayName("EXE-02a: Failed ticket handoff must not be reported as a successful escalation")
    void failedOwnershipTransferDoesNotCreateSuccessfulEscalation() {
        String ticketRef = "HIRR-TEST-9902A";
        TicketDto ticket = TicketDto.builder()
                .publicReference(ticketRef)
                .priority("CRITICAL")
                .severity("SEV1")
                .status("IN_PROGRESS")
                .build();
        when(ticketService.findTicketByReference(ticketRef)).thenReturn(Optional.of(ticket));
        doThrow(new IllegalStateException("assignment store unavailable"))
                .when(assignmentService).transferTicket(anyString(), any(TransferTicketRequest.class), anyLong(), anyString());

        TriggerEscalationRequest request = TriggerEscalationRequest.builder()
                .ticketReference(ticketRef)
                .triggerType(EscalationTriggerType.CRITICAL_SEVERITY)
                .reason("Critical incident")
                .triggerEventId("INC-9902A")
                .build();

        assertThrows(IllegalStateException.class,
                () -> executionService.triggerEscalation(request, "SYSTEM", "ENGINE"));
        assertTrue(executionService.listEscalations(null, ticketRef, 0, 20).isEmpty());
    }

    @Test
    @DisplayName("EXE-03: Multi-level advancement routes through Level 1 -> Level 2 -> Level 3 (Max)")
    void testMultiLevelAdvancement() {
        String ticketRef = "HIRR-TEST-9903";
        TicketDto ticket = TicketDto.builder()
                .publicReference(ticketRef)
                .priority("CRITICAL")
                .severity("SEV1")
                .status("IN_PROGRESS")
                .build();

        when(ticketService.findTicketByReference(ticketRef)).thenReturn(Optional.of(ticket));

        TriggerEscalationRequest req = TriggerEscalationRequest.builder()
                .ticketReference(ticketRef)
                .triggerType(EscalationTriggerType.CRITICAL_SEVERITY)
                .reason("Critical customer impact outage")
                .build();

        // Level 1: Team
        EscalationInstanceDto l1 = executionService.triggerEscalation(req, "OPERATOR", "AGENT");
        assertEquals(1, l1.getCurrentLevelNumber());
        assertEquals(EscalationTargetType.TEAM, l1.getCurrentTargetType());

        // Advance to Level 2: Support Manager
        EscalationInstanceDto l2 = executionService.advanceEscalation(l1.getId(), "LEAD_1", "SUPPORT_LEAD", "Tier 2 team unavailable");
        assertEquals(2, l2.getCurrentLevelNumber());
        assertEquals(EscalationTargetType.SUPPORT_MANAGER, l2.getCurrentTargetType());

        // Advance to Level 3: Escalation Manager
        EscalationInstanceDto l3 = executionService.advanceEscalation(l2.getId(), "MGR_1", "SUPPORT_MANAGER", "Executive incident commander required");
        assertEquals(3, l3.getCurrentLevelNumber());
        assertEquals(EscalationTargetType.ESCALATION_MANAGER, l3.getCurrentTargetType());

        // Advance past Level 3 -> Marks COMPLETED
        EscalationInstanceDto lMax = executionService.advanceEscalation(l3.getId(), "EXEC_1", "ESCALATION_MANAGER", "All levels completed");
        assertEquals(EscalationState.COMPLETED, lMax.getStatus());
        assertNotNull(lMax.getCompletedAt());
    }

    @Test
    @DisplayName("EXE-04: Acknowledgement transition updates state and preserves audit trail")
    void testAcknowledgement() {
        String ticketRef = "HIRR-TEST-9904";
        TicketDto ticket = TicketDto.builder()
                .publicReference(ticketRef)
                .priority("CRITICAL")
                .severity("SEV1")
                .status("IN_PROGRESS")
                .build();

        when(ticketService.findTicketByReference(ticketRef)).thenReturn(Optional.of(ticket));

        TriggerEscalationRequest req = TriggerEscalationRequest.builder()
                .ticketReference(ticketRef)
                .triggerType(EscalationTriggerType.SLA_FIRST_RESPONSE_BREACH)
                .reason("First-response breach")
                .build();

        EscalationInstanceDto instance = executionService.triggerEscalation(req, "SYSTEM", "ENGINE");
        assertEquals(EscalationState.AWAITING_ACKNOWLEDGEMENT, instance.getStatus());

        // Acknowledge escalation
        EscalationInstanceDto acked = executionService.acknowledgeEscalation(instance.getId(), "tech_specialist@hyrrapp.com", "Investigating defect logs");
        assertEquals(EscalationState.ACKNOWLEDGED, acked.getStatus());
        assertEquals("tech_specialist@hyrrapp.com", acked.getAcknowledgedBy());
        assertNotNull(acked.getAcknowledgedAt());

        List<EscalationHistoryDto> history = executionService.getEscalationHistory(instance.getId());
        assertTrue(history.stream().anyMatch(h -> h.getActionType() == EscalationActionType.ACKNOWLEDGED));
    }

    @Test
    @DisplayName("EXE-05: Cancellation of active escalation moves status to CANCELLED")
    void testCancellation() {
        String ticketRef = "HIRR-TEST-9905";
        TicketDto ticket = TicketDto.builder()
                .publicReference(ticketRef)
                .priority("CRITICAL")
                .status("IN_PROGRESS")
                .build();

        when(ticketService.findTicketByReference(ticketRef)).thenReturn(Optional.of(ticket));

        TriggerEscalationRequest req = TriggerEscalationRequest.builder()
                .ticketReference(ticketRef)
                .triggerType(EscalationTriggerType.MANUAL_ESCALATION)
                .reason("Manual escalation test")
                .build();

        EscalationInstanceDto instance = executionService.triggerEscalation(req, "AGENT_1", "SUPPORT_AGENT");
        EscalationInstanceDto cancelled = executionService.cancelEscalation(instance.getId(), "MGR_1", "Customer resolved issue independently");

        assertEquals(EscalationState.CANCELLED, cancelled.getStatus());
        assertNotNull(cancelled.getCancelledAt());

        // Attempting to advance a cancelled escalation throws IllegalStateException
        assertThrows(IllegalStateException.class, () -> executionService.advanceEscalation(cancelled.getId(), "AGENT_1", "AGENT", "Advance"));
    }

    @Test
    @DisplayName("EXE-06: Terminal tickets (RESOLVED/CLOSED/CANCELLED) cannot be escalated")
    void testTerminalTicketCannotBeEscalated() {
        String ticketRef = "HIRR-TEST-9906";
        TicketDto ticket = TicketDto.builder()
                .publicReference(ticketRef)
                .status("CANCELLED")
                .build();

        when(ticketService.findTicketByReference(ticketRef)).thenReturn(Optional.of(ticket));

        TriggerEscalationRequest req = TriggerEscalationRequest.builder()
                .ticketReference(ticketRef)
                .triggerType(EscalationTriggerType.MANUAL_ESCALATION)
                .reason("Escalation on closed ticket")
                .build();

        assertThrows(IllegalStateException.class, () -> executionService.triggerEscalation(req, "AGENT_1", "AGENT"));
    }
}

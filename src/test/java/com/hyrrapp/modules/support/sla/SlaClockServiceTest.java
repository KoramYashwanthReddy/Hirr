package com.hyrrapp.modules.support.sla;

import com.hyrrapp.modules.support.businesshours.dto.BusinessScheduleDto;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessScheduleServiceImpl;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessTimeCalculationServiceImpl;
import com.hyrrapp.modules.support.sla.dto.*;
import com.hyrrapp.modules.support.sla.service.SlaPolicyService;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import com.hyrrapp.modules.support.sla.service.impl.SlaPolicyServiceImpl;
import com.hyrrapp.modules.support.sla.service.impl.TicketSlaClockServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 47: Ticket SLA Clock Service - Lifecycle, State Transitions, Accumulation & Idempotency")
class SlaClockServiceTest {

    private BusinessScheduleService scheduleService;
    private BusinessTimeCalculationService calculationService;
    private SlaPolicyService policyService;
    private TicketSlaClockService clockService;

    @BeforeEach
    void setUp() {
        scheduleService = new BusinessScheduleServiceImpl();
        ((BusinessScheduleServiceImpl) scheduleService).init();

        calculationService = new BusinessTimeCalculationServiceImpl(scheduleService);

        policyService = new SlaPolicyServiceImpl();
        ((SlaPolicyServiceImpl) policyService).init();

        clockService = new TicketSlaClockServiceImpl(calculationService, scheduleService, policyService);
    }

    @Test
    @DisplayName("Clock-01: Initialize clocks creates FIRST_RESPONSE and RESOLUTION clocks")
    void testInitializeClocks() {
        String ticketRef = "TCK-TEST-001";
        Instant createdAt = Instant.parse("2026-06-08T04:00:00Z"); // Monday 09:30 IST

        List<TicketSlaClockDto> clocks = clockService.initializeClocksForTicket(ticketRef, createdAt, "AGENT_LEAD");
        assertNotNull(clocks);
        assertEquals(2, clocks.size());

        TicketSlaClockDto firstResp = clocks.stream()
                .filter(c -> c.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE)
                .findFirst().orElseThrow();
        assertEquals(SlaClockState.RUNNING, firstResp.getClockState());
        assertTrue(firstResp.getTargetMinutes() > 0);
        assertNotNull(firstResp.getDeadline());

        TicketSlaClockDto resolution = clocks.stream()
                .filter(c -> c.getCommitmentType() == SlaCommitmentType.RESOLUTION)
                .findFirst().orElseThrow();
        assertEquals(SlaClockState.RUNNING, resolution.getClockState());
        assertTrue(resolution.getTargetMinutes() > 0);
        assertNotNull(resolution.getDeadline());
    }

    @Test
    @DisplayName("Clock-02: Idempotent initialization does not recreate or duplicate clocks")
    void testIdempotentInitialization() {
        String ticketRef = "TCK-TEST-IDEMPOTENT";
        Instant createdAt = Instant.parse("2026-06-08T04:00:00Z");

        List<TicketSlaClockDto> firstCall = clockService.initializeClocksForTicket(ticketRef, createdAt, "SYSTEM");
        List<TicketSlaClockDto> secondCall = clockService.initializeClocksForTicket(ticketRef, createdAt, "SYSTEM");

        assertEquals(firstCall.size(), secondCall.size());
        assertEquals(firstCall.get(0).getId(), secondCall.get(0).getId());
        assertEquals(firstCall.get(1).getId(), secondCall.get(1).getId());
    }

    @Test
    @DisplayName("Clock-03: Transition RUNNING -> PAUSED checkpoints elapsed business minutes")
    void testTransitionRunningToPaused() {
        String ticketRef = "TCK-TEST-PAUSE";
        Instant start = Instant.parse("2026-06-08T04:00:00Z"); // Mon 09:30 IST
        List<TicketSlaClockDto> clocks = clockService.initializeClocksForTicket(ticketRef, start, "SYSTEM");
        TicketSlaClockDto clock = clocks.get(0);

        ClockTransitionRequest pauseReq = ClockTransitionRequest.builder()
                .targetState(SlaClockState.PAUSED)
                .reason("Waiting on customer reply")
                .build();

        TicketSlaClockDto pausedClock = clockService.transitionClock(clock.getId(), pauseReq, "SUPPORT_AGENT");
        assertEquals(SlaClockState.PAUSED, pausedClock.getClockState());
        assertNotNull(pausedClock.getPausedAt());

        List<SlaClockTransitionDto> transitions = clockService.getClockTransitions(clock.getId());
        assertTrue(transitions.size() >= 2); // Initial + Pause
        SlaClockTransitionDto lastTransition = transitions.get(transitions.size() - 1);
        assertEquals(SlaClockState.RUNNING, lastTransition.getFromState());
        assertEquals(SlaClockState.PAUSED, lastTransition.getToState());
        assertEquals("Waiting on customer reply", lastTransition.getReason());
    }

    @Test
    @DisplayName("Clock-04: Transition PAUSED -> RUNNING recalculates deadline and resumes clock")
    void testTransitionPausedToRunning() {
        String ticketRef = "TCK-TEST-RESUME";
        Instant start = Instant.parse("2026-06-08T04:00:00Z");
        List<TicketSlaClockDto> clocks = clockService.initializeClocksForTicket(ticketRef, start, "SYSTEM");
        TicketSlaClockDto clock = clocks.get(0);

        // Pause
        clockService.transitionClock(clock.getId(), ClockTransitionRequest.builder()
                .targetState(SlaClockState.PAUSED)
                .reason("Customer on leave")
                .build(), "AGENT");

        // Resume
        TicketSlaClockDto resumedClock = clockService.transitionClock(clock.getId(), ClockTransitionRequest.builder()
                .targetState(SlaClockState.RUNNING)
                .reason("Customer replied")
                .build(), "AGENT");

        assertEquals(SlaClockState.RUNNING, resumedClock.getClockState());
        assertNull(resumedClock.getPausedAt());
        assertNotNull(resumedClock.getDeadline());
    }

    @Test
    @DisplayName("Clock-05: Transition to COMPLETED sets completedAt and locks state")
    void testTransitionToCompleted() {
        String ticketRef = "TCK-TEST-COMPLETE";
        Instant start = Instant.parse("2026-06-08T04:00:00Z");
        List<TicketSlaClockDto> clocks = clockService.initializeClocksForTicket(ticketRef, start, "SYSTEM");
        TicketSlaClockDto clock = clocks.get(0);

        TicketSlaClockDto completedClock = clockService.transitionClock(clock.getId(), ClockTransitionRequest.builder()
                .targetState(SlaClockState.COMPLETED)
                .reason("First response sent via email")
                .build(), "AGENT");

        assertEquals(SlaClockState.COMPLETED, completedClock.getClockState());
        assertNotNull(completedClock.getCompletedAt());
        assertEquals(100.0, completedClock.getProgressPercentage());

        // Subsequent transition on COMPLETED throws IllegalStateException
        assertThrows(IllegalStateException.class, () -> clockService.transitionClock(clock.getId(), ClockTransitionRequest.builder()
                .targetState(SlaClockState.RUNNING)
                .build(), "AGENT"));
    }

    @Test
    @DisplayName("Clock-06: Transition to CANCELLED locks state")
    void testTransitionToCancelled() {
        String ticketRef = "TCK-TEST-CANCEL";
        Instant start = Instant.parse("2026-06-08T04:00:00Z");
        List<TicketSlaClockDto> clocks = clockService.initializeClocksForTicket(ticketRef, start, "SYSTEM");
        TicketSlaClockDto clock = clocks.get(0);

        TicketSlaClockDto cancelledClock = clockService.transitionClock(clock.getId(), ClockTransitionRequest.builder()
                .targetState(SlaClockState.CANCELLED)
                .reason("Ticket marked as duplicate")
                .build(), "AGENT");

        assertEquals(SlaClockState.CANCELLED, cancelledClock.getClockState());

        // Subsequent transition on CANCELLED throws IllegalStateException
        assertThrows(IllegalStateException.class, () -> clockService.transitionClock(clock.getId(), ClockTransitionRequest.builder()
                .targetState(SlaClockState.RUNNING)
                .build(), "AGENT"));
    }

    @Test
    @DisplayName("Clock-07: Lifecycle events drive clocks automatically")
    void testLifecycleEventsDriveClocks() {
        String ticketRef = "TCK-TEST-LIFECYCLE";
        Instant now = Instant.now();

        // 1. Initial event: ticket created
        List<TicketSlaClockDto> initial = clockService.handleTicketLifecycleEvent(ticketRef, "TICKET_CREATED", now, "CUSTOMER", "Created via portal");
        assertEquals(2, initial.size());
        assertTrue(initial.stream().allMatch(c -> c.getClockState() == SlaClockState.RUNNING));

        // 2. Agent first response
        List<TicketSlaClockDto> afterResp = clockService.handleTicketLifecycleEvent(ticketRef, "AGENT_FIRST_RESPONSE", now, "AGENT", "Replied to customer");
        TicketSlaClockDto frClock = afterResp.stream().filter(c -> c.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE).findFirst().orElseThrow();
        assertEquals(SlaClockState.COMPLETED, frClock.getClockState());

        TicketSlaClockDto resClock = afterResp.stream().filter(c -> c.getCommitmentType() == SlaCommitmentType.RESOLUTION).findFirst().orElseThrow();
        assertEquals(SlaClockState.RUNNING, resClock.getClockState());

        // 3. Put ticket in waiting state
        List<TicketSlaClockDto> afterWait = clockService.handleTicketLifecycleEvent(ticketRef, "STATUS_WAITING_ON_CUSTOMER", now, "AGENT", "Need logs");
        TicketSlaClockDto resClockPaused = afterWait.stream().filter(c -> c.getCommitmentType() == SlaCommitmentType.RESOLUTION).findFirst().orElseThrow();
        assertEquals(SlaClockState.PAUSED, resClockPaused.getClockState());

        // 4. Ticket resolved
        List<TicketSlaClockDto> afterResolved = clockService.handleTicketLifecycleEvent(ticketRef, "TICKET_RESOLVED", now, "AGENT", "Issue fixed");
        TicketSlaClockDto resClockCompleted = afterResolved.stream().filter(c -> c.getCommitmentType() == SlaCommitmentType.RESOLUTION).findFirst().orElseThrow();
        assertEquals(SlaClockState.COMPLETED, resClockCompleted.getClockState());
    }

    @Test
    @DisplayName("Lifecycle events use occurrence timestamps and ignore stale events")
    void lifecycleEventsUseOccurrenceTimeAndIgnoreOutOfOrderEvents() {
        String ticketRef = "TCK-SLA-EVENT-TIME";
        Instant createdAt = Instant.parse("2026-11-20T04:00:00Z");
        List<TicketSlaClockDto> created = clockService.handleTicketLifecycleEvent(
                ticketRef, "TICKET_CREATED", createdAt, "CUSTOMER", "Created");
        TicketSlaClockDto resolutionClock = created.stream()
                .filter(clock -> clock.getCommitmentType() == SlaCommitmentType.RESOLUTION)
                .findFirst().orElseThrow();
        assertEquals(createdAt, resolutionClock.getStartedAt());

        Instant waitingAt = createdAt.plus(15, ChronoUnit.MINUTES);
        clockService.handleTicketLifecycleEvent(ticketRef, "STATUS_WAITING_ON_CUSTOMER", waitingAt,
                "AGENT", "Waiting for customer");
        TicketSlaClockDto paused = clockService.getClockById(resolutionClock.getId()).orElseThrow();
        assertEquals(SlaClockState.PAUSED, paused.getClockState());
        assertEquals(waitingAt, paused.getPausedAt());
        assertEquals(waitingAt, paused.getLastTransitionAt());

        Instant resumedAt = createdAt.plus(30, ChronoUnit.MINUTES);
        clockService.handleTicketLifecycleEvent(ticketRef, "STATUS_IN_PROGRESS", resumedAt,
                "AGENT", "Work resumed");
        TicketSlaClockDto resumed = clockService.getClockById(resolutionClock.getId()).orElseThrow();
        assertEquals(SlaClockState.RUNNING, resumed.getClockState());
        assertEquals(resumedAt, resumed.getLastTransitionAt());

        clockService.handleTicketLifecycleEvent(ticketRef, "STATUS_WAITING_ON_CUSTOMER",
                createdAt.plus(20, ChronoUnit.MINUTES), "AGENT", "Delayed stale event");
        TicketSlaClockDto afterStaleEvent = clockService.getClockById(resolutionClock.getId()).orElseThrow();
        assertEquals(SlaClockState.RUNNING, afterStaleEvent.getClockState());
        assertEquals(resumedAt, afterStaleEvent.getLastTransitionAt());
        assertEquals(3, clockService.getClockTransitions(resolutionClock.getId()).size());
    }
}


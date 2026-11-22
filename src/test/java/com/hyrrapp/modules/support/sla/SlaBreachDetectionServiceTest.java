package com.hyrrapp.modules.support.sla;

import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessScheduleServiceImpl;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessTimeCalculationServiceImpl;
import com.hyrrapp.modules.support.sla.deadline.dto.*;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.sla.deadline.service.SlaDeadlineCalculationService;
import com.hyrrapp.modules.support.sla.deadline.service.impl.SlaBreachDetectionServiceImpl;
import com.hyrrapp.modules.support.sla.deadline.service.impl.SlaDeadlineCalculationServiceImpl;
import com.hyrrapp.modules.support.sla.dto.ClockTransitionRequest;
import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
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

@DisplayName("Module 48: SLA Breach Detection Engine - Qualification, Lateness & Deduplication Verification")
class SlaBreachDetectionServiceTest {

    private BusinessScheduleService scheduleService;
    private BusinessTimeCalculationService calculationService;
    private SlaPolicyService policyService;
    private TicketSlaClockService clockService;
    private SlaDeadlineCalculationService deadlineService;
    private SlaBreachDetectionService breachDetectionService;

    @BeforeEach
    void setUp() {
        scheduleService = new BusinessScheduleServiceImpl();
        ((BusinessScheduleServiceImpl) scheduleService).init();

        calculationService = new BusinessTimeCalculationServiceImpl(scheduleService);

        policyService = new SlaPolicyServiceImpl();
        ((SlaPolicyServiceImpl) policyService).init();

        clockService = new TicketSlaClockServiceImpl(calculationService, scheduleService, policyService);
        deadlineService = new SlaDeadlineCalculationServiceImpl(calculationService, scheduleService, clockService);
        breachDetectionService = new SlaBreachDetectionServiceImpl(deadlineService, clockService, calculationService);
    }

    @Test
    @DisplayName("Ticket waiting pauses SLA clocks and active progress resumes them")
    void testTicketStatusChangesPauseAndResumeClocks() {
        String ticketRef = "TCK-STATUS-CLOCK-01";
        Instant createdAt = Instant.parse("2026-06-08T04:00:00Z");
        clockService.initializeClocksForTicket(ticketRef, createdAt, "SYSTEM");

        breachDetectionService.onTicketStatusChanged(ticketRef, "WAITING_FOR_CUSTOMER",
                createdAt.plus(10, ChronoUnit.MINUTES), "agent@example.invalid", "Waiting for customer");
        assertTrue(clockService.getTicketClocks(ticketRef).stream()
                .allMatch(clock -> clock.getClockState() == SlaClockState.PAUSED));

        breachDetectionService.onTicketStatusChanged(ticketRef, "IN_PROGRESS",
                createdAt.plus(20, ChronoUnit.MINUTES), "customer@example.invalid", "Customer replied");
        assertTrue(clockService.getTicketClocks(ticketRef).stream()
                .allMatch(clock -> clock.getClockState() == SlaClockState.RUNNING));
    }

    @Test
    @DisplayName("BDT-01: Qualifying public agent response before deadline marks commitment MET")
    void testQualifyingResponseBeforeDeadline() {
        String ticketRef = "TCK-BDT-001";
        Instant created = Instant.parse("2026-06-08T04:00:00Z"); // Mon 09:30 IST
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        TicketSlaDeadlineDto frBefore = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.FIRST_RESPONSE).orElseThrow();
        Instant responseTime = created.plus(30, ChronoUnit.MINUTES); // 30 mins after creation, deadline is +60 mins

        // Agent public reply
        breachDetectionService.onQualifyingFirstResponseRecorded(ticketRef, responseTime, "AGENT", "agent@hyrrapp.com");

        TicketSlaDeadlineDto frAfter = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.FIRST_RESPONSE).orElseThrow();
        assertEquals(DeadlineStatus.MET, frAfter.getStatus());
        assertEquals(responseTime, frAfter.getActualCompletionAt());

        // Zero breaches should be recorded
        List<SlaBreachRecordDto> breaches = breachDetectionService.listBreaches(SlaCommitmentType.FIRST_RESPONSE, null, ticketRef, null, null, 0, 10);
        assertTrue(breaches.isEmpty());
    }

    @Test
    @DisplayName("BDT-02: Qualifying public agent response after deadline marks BREACHED and records late breach")
    void testQualifyingResponseAfterDeadline() {
        String ticketRef = "TCK-BDT-002";
        Instant created = Instant.parse("2026-06-08T04:00:00Z"); // Mon 09:30 IST
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        TicketSlaDeadlineDto frBefore = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.FIRST_RESPONSE).orElseThrow();
        Instant responseTime = frBefore.getCalculatedDeadline().plus(45, ChronoUnit.MINUTES); // 45 mins late!

        // Agent public reply arriving after deadline
        breachDetectionService.onQualifyingFirstResponseRecorded(ticketRef, responseTime, "AGENT", "agent@hyrrapp.com");

        TicketSlaDeadlineDto frAfter = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.FIRST_RESPONSE).orElseThrow();
        assertEquals(DeadlineStatus.BREACHED, frAfter.getStatus());
        assertEquals(responseTime, frAfter.getActualCompletionAt());

        // Confirmed late response breach record
        List<SlaBreachRecordDto> breaches = breachDetectionService.listBreaches(SlaCommitmentType.FIRST_RESPONSE, null, ticketRef, null, null, 0, 10);
        assertEquals(1, breaches.size());
        SlaBreachRecordDto breach = breaches.get(0);
        assertEquals(BreachReason.LATE_FIRST_RESPONSE, breach.getBreachReason());
        assertEquals(BreachStatus.RESOLVED_LATE, breach.getStatus());
        assertEquals(responseTime, breach.getActualCompletionAt());
    }

    @Test
    @DisplayName("BDT-03: Internal notes strictly do NOT qualify as customer response")
    void testInternalNotesDoNotQualify() {
        String ticketRef = "TCK-BDT-003";
        Instant created = Instant.parse("2026-06-08T04:00:00Z");
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        Instant noteTime = created.plus(15, ChronoUnit.MINUTES);
        // Internal note added
        breachDetectionService.onQualifyingFirstResponseRecorded(ticketRef, noteTime, "INTERNAL_NOTE", "agent@hyrrapp.com");

        TicketSlaDeadlineDto fr = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.FIRST_RESPONSE).orElseThrow();
        // Deadline must still be RUNNING with actualCompletionAt == null!
        assertEquals(DeadlineStatus.RUNNING, fr.getStatus());
        assertNull(fr.getActualCompletionAt());
    }

    @Test
    @DisplayName("BDT-04: Customer messages do NOT satisfy first-response commitment")
    void testCustomerMessagesDoNotQualify() {
        String ticketRef = "TCK-BDT-004";
        Instant created = Instant.parse("2026-06-08T04:00:00Z");
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        Instant customerMsgTime = created.plus(10, ChronoUnit.MINUTES);
        breachDetectionService.onQualifyingFirstResponseRecorded(ticketRef, customerMsgTime, "CUSTOMER", "customer@user.com");

        TicketSlaDeadlineDto fr = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.FIRST_RESPONSE).orElseThrow();
        assertEquals(DeadlineStatus.RUNNING, fr.getStatus());
        assertNull(fr.getActualCompletionAt());
    }

    @Test
    @DisplayName("BDT-05: Resolution before deadline marks commitment MET")
    void testResolutionBeforeDeadline() {
        String ticketRef = "TCK-BDT-005";
        Instant created = Instant.parse("2026-06-08T04:00:00Z");
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        TicketSlaDeadlineDto resBefore = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.RESOLUTION).orElseThrow();
        Instant resolvedTime = resBefore.getCalculatedDeadline().minus(120, ChronoUnit.MINUTES);

        breachDetectionService.onTicketResolved(ticketRef, resolvedTime, "lead@hyrrapp.com");

        TicketSlaDeadlineDto resAfter = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.RESOLUTION).orElseThrow();
        assertEquals(DeadlineStatus.MET, resAfter.getStatus());
        assertEquals(resolvedTime, resAfter.getActualCompletionAt());

        List<SlaBreachRecordDto> breaches = breachDetectionService.listBreaches(SlaCommitmentType.RESOLUTION, null, ticketRef, null, null, 0, 10);
        assertTrue(breaches.isEmpty());
    }

    @Test
    @DisplayName("BDT-06: Resolution after deadline confirms LATE_RESOLUTION breach")
    void testResolutionAfterDeadline() {
        String ticketRef = "TCK-BDT-006";
        Instant created = Instant.parse("2026-06-08T04:00:00Z");
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        TicketSlaDeadlineDto resBefore = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.RESOLUTION).orElseThrow();
        Instant resolvedTime = resBefore.getCalculatedDeadline().plus(60, ChronoUnit.MINUTES);

        breachDetectionService.onTicketResolved(ticketRef, resolvedTime, "lead@hyrrapp.com");

        TicketSlaDeadlineDto resAfter = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.RESOLUTION).orElseThrow();
        assertEquals(DeadlineStatus.BREACHED, resAfter.getStatus());
        assertEquals(resolvedTime, resAfter.getActualCompletionAt());

        List<SlaBreachRecordDto> breaches = breachDetectionService.listBreaches(SlaCommitmentType.RESOLUTION, null, ticketRef, null, null, 0, 10);
        assertEquals(1, breaches.size());
        assertEquals(BreachReason.LATE_RESOLUTION, breaches.get(0).getBreachReason());
    }

    @Test
    @DisplayName("BDT-07: Paused clock is NOT marked as breached while in permitted pause")
    void testPausedClockNotBreached() {
        String ticketRef = "TCK-BDT-007";
        Instant created = Instant.parse("2026-06-08T04:00:00Z");
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        TicketSlaDeadlineDto res = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.RESOLUTION).orElseThrow();

        // Pause both clocks for ticket to test paused invariant
        List<TicketSlaDeadlineDto> allDeadlines = deadlineService.getTicketDeadlines(ticketRef);
        for (TicketSlaDeadlineDto dl : allDeadlines) {
            clockService.transitionClock(dl.getClockId(), ClockTransitionRequest.builder()
                    .targetState(SlaClockState.PAUSED)
                    .reason("Waiting on external provider fix")
                    .build(), "AGENT");
        }

        // Evaluate breaches at a time past the initial deadline
        Instant farFuture = res.getCalculatedDeadline().plus(10, ChronoUnit.DAYS);
        List<SlaBreachRecordDto> breaches = breachDetectionService.evaluateTicketBreaches(ticketRef, farFuture);

        // While clock is paused, no active breach is confirmed for the resolution deadline
        boolean resolutionBreached = breaches.stream().anyMatch(b -> b.getCommitmentType() == SlaCommitmentType.RESOLUTION);
        assertFalse(resolutionBreached);
        assertTrue(breaches.isEmpty());
        TicketSlaDeadlineDto updatedRes = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.RESOLUTION).orElseThrow();
        assertEquals(DeadlineStatus.PAUSED, updatedRes.getStatus());
    }

    @Test
    @DisplayName("BDT-08: Open running clock past deadline confirms active breach")
    void testOpenClockPastDeadlineConfirmedBreach() {
        String ticketRef = "TCK-BDT-008";
        Instant created = Instant.parse("2026-06-08T04:00:00Z");
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        TicketSlaDeadlineDto fr = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.FIRST_RESPONSE).orElseThrow();
        Instant pastDeadlineTime = fr.getCalculatedDeadline().plus(30, ChronoUnit.MINUTES);

        List<SlaBreachRecordDto> breaches = breachDetectionService.evaluateTicketBreaches(ticketRef, pastDeadlineTime);
        assertFalse(breaches.isEmpty());

        SlaBreachRecordDto frBreach = breaches.stream()
                .filter(b -> b.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE)
                .findFirst().orElseThrow();
        assertEquals(BreachReason.FIRST_RESPONSE_TARGET_EXCEEDED, frBreach.getBreachReason());
        assertEquals(BreachStatus.CONFIRMED, frBreach.getStatus());
    }

    @Test
    @DisplayName("BDT-09: Deduplication prevents duplicate breach records upon repeated evaluation")
    void testBreachDeduplication() {
        String ticketRef = "TCK-BDT-009";
        Instant created = Instant.parse("2026-06-08T04:00:00Z");
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        TicketSlaDeadlineDto fr = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.FIRST_RESPONSE).orElseThrow();
        Instant evalTime = fr.getCalculatedDeadline().plus(20, ChronoUnit.MINUTES);

        // Run evaluator 3 times
        breachDetectionService.evaluateTicketBreaches(ticketRef, evalTime);
        breachDetectionService.evaluateTicketBreaches(ticketRef, evalTime);
        List<SlaBreachRecordDto> breaches = breachDetectionService.evaluateTicketBreaches(ticketRef, evalTime);

        // Exactly 1 breach record must exist for FIRST_RESPONSE
        long frBreachCount = breaches.stream().filter(b -> b.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE).count();
        assertEquals(1, frBreachCount);
    }

    @Test
    @DisplayName("BDT-10: Ticket reopening preserves historical breach evidence")
    void testReopeningPreservesBreachHistory() {
        String ticketRef = "TCK-BDT-010";
        Instant created = Instant.parse("2026-06-08T04:00:00Z");
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        TicketSlaDeadlineDto res = deadlineService.getTicketDeadline(ticketRef, SlaCommitmentType.RESOLUTION).orElseThrow();
        Instant lateResolved = res.getCalculatedDeadline().plus(60, ChronoUnit.MINUTES);
        breachDetectionService.onTicketResolved(ticketRef, lateResolved, "agent@hyrrapp.com");

        // Verify breach exists
        List<SlaBreachRecordDto> initialBreaches = breachDetectionService.listBreaches(SlaCommitmentType.RESOLUTION, null, ticketRef, null, null, 0, 10);
        assertEquals(1, initialBreaches.size());

        // Reopen ticket
        breachDetectionService.onTicketReopened(ticketRef, lateResolved.plus(1, ChronoUnit.DAYS), "customer@user.com");

        // Verify historical breach record was NOT erased
        List<SlaBreachRecordDto> afterReopenBreaches = breachDetectionService.listBreaches(SlaCommitmentType.RESOLUTION, null, ticketRef, null, null, 0, 10);
        assertEquals(1, afterReopenBreaches.size());
        assertEquals(initialBreaches.get(0).getId(), afterReopenBreaches.get(0).getId());
    }

    @Test
    @DisplayName("BDT-11: Cancelling a ticket durably cancels pending deadlines and suppresses later breach detection")
    void testCancellationCancelsPendingDeadlines() {
        String ticketRef = "TCK-BDT-011";
        Instant created = Instant.parse("2026-06-08T04:00:00Z");
        deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");
        Instant cancelledAt = created.plus(20, ChronoUnit.MINUTES);

        breachDetectionService.onTicketCancelled(ticketRef, cancelledAt, "agent@hyrrapp.com");

        List<TicketSlaDeadlineDto> cancelled = deadlineService.getTicketDeadlines(ticketRef);
        assertTrue(cancelled.stream().allMatch(dl -> dl.getStatus() == DeadlineStatus.CANCELLED));

        Instant afterDeadlines = cancelled.stream()
                .map(TicketSlaDeadlineDto::getCalculatedDeadline)
                .max(Instant::compareTo)
                .orElseThrow()
                .plus(1, ChronoUnit.DAYS);
        assertTrue(breachDetectionService.evaluateTicketBreaches(ticketRef, afterDeadlines).isEmpty());
        assertTrue(breachDetectionService.listBreaches(null, null, ticketRef, null, null, 0, 10).isEmpty());
    }
}

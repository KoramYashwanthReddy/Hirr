package com.hyrrapp.modules.support.sla;

import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessScheduleServiceImpl;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessTimeCalculationServiceImpl;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaDeadlineHistoryDto;
import com.hyrrapp.modules.support.sla.deadline.dto.TicketSlaDeadlineDto;
import com.hyrrapp.modules.support.sla.deadline.service.SlaDeadlineCalculationService;
import com.hyrrapp.modules.support.sla.deadline.service.impl.SlaDeadlineCalculationServiceImpl;
import com.hyrrapp.modules.support.sla.dto.ClockTransitionRequest;
import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto;
import com.hyrrapp.modules.support.sla.service.SlaPolicyService;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import com.hyrrapp.modules.support.sla.service.impl.SlaPolicyServiceImpl;
import com.hyrrapp.modules.support.sla.service.impl.TicketSlaClockServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 48: SLA Deadline Calculation Engine - Precision & Invariant Verification")
class SlaDeadlineCalculationServiceTest {

    private BusinessScheduleService scheduleService;
    private BusinessTimeCalculationService calculationService;
    private SlaPolicyService policyService;
    private TicketSlaClockService clockService;
    private SlaDeadlineCalculationService deadlineService;

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    @BeforeEach
    void setUp() {
        scheduleService = new BusinessScheduleServiceImpl();
        ((BusinessScheduleServiceImpl) scheduleService).init();

        calculationService = new BusinessTimeCalculationServiceImpl(scheduleService);

        policyService = new SlaPolicyServiceImpl();
        ((SlaPolicyServiceImpl) policyService).init();

        clockService = new TicketSlaClockServiceImpl(calculationService, scheduleService, policyService);
        deadlineService = new SlaDeadlineCalculationServiceImpl(calculationService, scheduleService, clockService);
    }

    @Test
    @DisplayName("DLC-01: First-response deadline calculation inside business hours")
    void testFirstResponseInsideHours() {
        String ticketRef = "TCK-DL-001";
        // Monday 2026-06-08 10:00 IST + 60 min target -> 11:00 IST
        Instant created = ZonedDateTime.of(2026, 6, 8, 10, 0, 0, 0, IST).toInstant();

        List<TicketSlaDeadlineDto> deadlines = deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");
        assertNotNull(deadlines);
        assertEquals(2, deadlines.size());

        TicketSlaDeadlineDto fr = deadlines.stream()
                .filter(d -> d.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE)
                .findFirst().orElseThrow();

        ZonedDateTime deadlineZdt = fr.getCalculatedDeadline().atZone(IST);
        assertEquals(LocalDate.of(2026, 6, 8), deadlineZdt.toLocalDate());
        assertEquals(LocalTime.of(11, 0), deadlineZdt.toLocalTime());
        assertEquals(DeadlineStatus.RUNNING, fr.getStatus());
    }

    @Test
    @DisplayName("DLC-02: First-response deadline crossing evening closing time (17:30 + 60m -> next day 09:30)")
    void testFirstResponseCrossingClosing() {
        String ticketRef = "TCK-DL-002";
        // Monday 2026-06-08 17:30 IST + 60m target -> 30m Mon (to 18:00) + 30m Tue -> Tue 09:30 IST
        Instant created = ZonedDateTime.of(2026, 6, 8, 17, 30, 0, 0, IST).toInstant();

        List<TicketSlaDeadlineDto> deadlines = deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");
        TicketSlaDeadlineDto fr = deadlines.stream()
                .filter(d -> d.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE)
                .findFirst().orElseThrow();

        ZonedDateTime deadlineZdt = fr.getCalculatedDeadline().atZone(IST);
        assertEquals(LocalDate.of(2026, 6, 9), deadlineZdt.toLocalDate());
        assertEquals(LocalTime.of(9, 30), deadlineZdt.toLocalTime());
    }

    @Test
    @DisplayName("DLC-03: Deadline spanning a weekend (Fri 17:30 + 60m -> Mon 09:30)")
    void testDeadlineSpanningWeekend() {
        String ticketRef = "TCK-DL-003";
        // Friday 2026-06-12 17:30 IST + 60m target -> rolls over Sat/Sun to Monday 09:30 IST
        Instant created = ZonedDateTime.of(2026, 6, 12, 17, 30, 0, 0, IST).toInstant();

        List<TicketSlaDeadlineDto> deadlines = deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");
        TicketSlaDeadlineDto fr = deadlines.stream()
                .filter(d -> d.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE)
                .findFirst().orElseThrow();

        ZonedDateTime deadlineZdt = fr.getCalculatedDeadline().atZone(IST);
        assertEquals(LocalDate.of(2026, 6, 15), deadlineZdt.toLocalDate()); // Monday
        assertEquals(LocalTime.of(9, 30), deadlineZdt.toLocalTime());
    }

    @Test
    @DisplayName("DLC-04: Deadline spanning a holiday (Dec 31 17:30 + 60m skips New Year holiday -> Jan 4)")
    void testDeadlineSpanningHoliday() {
        String ticketRef = "TCK-DL-004";
        // Thursday 2026-12-31 17:30 IST + 60m target
        // Friday 2027-01-01 is New Year's Day (holiday), Sat/Sun weekend -> Monday 2027-01-04 09:30 IST
        Instant created = ZonedDateTime.of(2026, 12, 31, 17, 30, 0, 0, IST).toInstant();

        List<TicketSlaDeadlineDto> deadlines = deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");
        TicketSlaDeadlineDto fr = deadlines.stream()
                .filter(d -> d.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE)
                .findFirst().orElseThrow();

        ZonedDateTime deadlineZdt = fr.getCalculatedDeadline().atZone(IST);
        assertEquals(LocalDate.of(2027, 1, 4), deadlineZdt.toLocalDate());
        assertEquals(LocalTime.of(9, 30), deadlineZdt.toLocalTime());
    }

    @Test
    @DisplayName("DLC-05: Resolution deadline with standard target (1440m = 2.66 business days)")
    void testResolutionDeadlineCalculation() {
        String ticketRef = "TCK-DL-005";
        // Monday 2026-06-08 09:00 IST + 1440 mins (2.66 days of 540 min/day)
        // Day 1 (Mon): 540m -> 900m remaining
        // Day 2 (Tue): 540m -> 360m remaining
        // Day 3 (Wed): 360m -> 09:00 + 6 hours = 15:00 IST
        Instant created = ZonedDateTime.of(2026, 6, 8, 9, 0, 0, 0, IST).toInstant();

        List<TicketSlaDeadlineDto> deadlines = deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");
        TicketSlaDeadlineDto res = deadlines.stream()
                .filter(d -> d.getCommitmentType() == SlaCommitmentType.RESOLUTION)
                .findFirst().orElseThrow();

        ZonedDateTime deadlineZdt = res.getCalculatedDeadline().atZone(IST);
        assertEquals(LocalDate.of(2026, 6, 10), deadlineZdt.toLocalDate()); // Wednesday
        assertEquals(LocalTime.of(15, 0), deadlineZdt.toLocalTime());
    }

    @Test
    @DisplayName("DLC-06: Recalculation after valid clock pause/resume preserves audit history")
    void testRecalculationAfterPauseResume() {
        String ticketRef = "TCK-DL-006";
        Instant created = Instant.parse("2026-06-08T04:00:00Z"); // Mon 09:30 IST
        List<TicketSlaDeadlineDto> initial = deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");
        TicketSlaDeadlineDto initialFr = initial.get(0);
        Instant originalDeadline = initialFr.getCalculatedDeadline();

        // 1. Pause clock
        clockService.transitionClock(initialFr.getClockId(), ClockTransitionRequest.builder()
                .targetState(SlaClockState.PAUSED)
                .reason("Waiting on customer")
                .build(), "AGENT");

        // 2. Resume clock
        clockService.transitionClock(initialFr.getClockId(), ClockTransitionRequest.builder()
                .targetState(SlaClockState.RUNNING)
                .reason("Customer replied")
                .build(), "AGENT");

        // 3. Recalculate deadline
        List<TicketSlaDeadlineDto> recalculated = deadlineService.recalculateDeadlinesForTicket(
                ticketRef, "Clock resumed after customer response", "CLOCK_RESUMED", "SUPPORT_AGENT");

        TicketSlaDeadlineDto updatedFr = recalculated.get(0);
        assertEquals(1, updatedFr.getRecalculationCount());
        assertNotNull(updatedFr.getCalculatedDeadline());

        List<SlaDeadlineHistoryDto> history = deadlineService.getDeadlineHistory(updatedFr.getId());
        assertEquals(1, history.size());
        assertEquals(originalDeadline, history.get(0).getPreviousDeadline());
        assertEquals("CLOCK_RESUMED", history.get(0).getTriggerEvent());
    }

    @Test
    @DisplayName("DLC-07: Idempotent calculation does not duplicate deadline records")
    void testIdempotentCalculation() {
        String ticketRef = "TCK-DL-007";
        Instant created = Instant.now();

        List<TicketSlaDeadlineDto> first = deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");
        List<TicketSlaDeadlineDto> second = deadlineService.calculateDeadlinesForTicket(ticketRef, created, "SYSTEM");

        assertEquals(first.size(), second.size());
        assertEquals(first.get(0).getId(), second.get(0).getId());
        assertEquals(first.get(1).getId(), second.get(1).getId());
    }
}


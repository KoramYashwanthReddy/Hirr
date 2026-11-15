package com.hyrrapp.modules.support.sla;

import com.hyrrapp.modules.support.businesshours.dto.*;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessScheduleServiceImpl;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessTimeCalculationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 47: Business Time Calculation Engine - 20 Boundary Conditions & Precision Verification")
class BusinessTimeCalculationServiceTest {

    private BusinessScheduleService scheduleService;
    private BusinessTimeCalculationService calculationService;

    private static final String GLOBAL_SCHEDULE = "SCHED-GLOBAL-STANDARD"; // Mon-Fri 09:00-18:00 IST (UTC+05:30)
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final ZoneId US_EASTERN = ZoneId.of("America/New_York");

    @BeforeEach
    void setUp() {
        scheduleService = new BusinessScheduleServiceImpl();
        ((BusinessScheduleServiceImpl) scheduleService).init();
        calculationService = new BusinessTimeCalculationServiceImpl(scheduleService);
    }

    // =========================================================================
    // Boundary Conditions 1 to 8: isBusinessTime Tests
    // =========================================================================

    @Test
    @DisplayName("BC-01: Inside normal operating hours returns true")
    void testInsideNormalOperatingHours() {
        // Wednesday 2026-06-10 at 11:30 IST
        ZonedDateTime zdt = ZonedDateTime.of(2026, 6, 10, 11, 30, 0, 0, IST);
        assertTrue(calculationService.isBusinessTime(zdt.toInstant(), GLOBAL_SCHEDULE));
    }

    @Test
    @DisplayName("BC-02: Outside hours before morning opening returns false")
    void testBeforeMorningOpening() {
        // Wednesday 2026-06-10 at 08:30 IST
        ZonedDateTime zdt = ZonedDateTime.of(2026, 6, 10, 8, 30, 0, 0, IST);
        assertFalse(calculationService.isBusinessTime(zdt.toInstant(), GLOBAL_SCHEDULE));
    }

    @Test
    @DisplayName("BC-03: Outside hours after evening closing returns false")
    void testAfterEveningClosing() {
        // Wednesday 2026-06-10 at 18:30 IST
        ZonedDateTime zdt = ZonedDateTime.of(2026, 6, 10, 18, 30, 0, 0, IST);
        assertFalse(calculationService.isBusinessTime(zdt.toInstant(), GLOBAL_SCHEDULE));
    }

    @Test
    @DisplayName("BC-04: Exactly on opening boundary (09:00:00) is business time (start-inclusive)")
    void testExactlyOnOpeningBoundary() {
        // Wednesday 2026-06-10 at 09:00:00 IST
        ZonedDateTime zdt = ZonedDateTime.of(2026, 6, 10, 9, 0, 0, 0, IST);
        assertTrue(calculationService.isBusinessTime(zdt.toInstant(), GLOBAL_SCHEDULE));
    }

    @Test
    @DisplayName("BC-05: Exactly on closing boundary (18:00:00) is not business time (end-exclusive)")
    void testExactlyOnClosingBoundary() {
        // Wednesday 2026-06-10 at 18:00:00 IST
        ZonedDateTime zdt = ZonedDateTime.of(2026, 6, 10, 18, 0, 0, 0, IST);
        assertFalse(calculationService.isBusinessTime(zdt.toInstant(), GLOBAL_SCHEDULE));
    }

    @Test
    @DisplayName("BC-06: Weekend Saturday & Sunday returns false")
    void testWeekendReturnsFalse() {
        // Saturday 2026-06-13 at 12:00 IST
        ZonedDateTime sat = ZonedDateTime.of(2026, 6, 13, 12, 0, 0, 0, IST);
        assertFalse(calculationService.isBusinessTime(sat.toInstant(), GLOBAL_SCHEDULE));

        // Sunday 2026-06-14 at 12:00 IST
        ZonedDateTime sun = ZonedDateTime.of(2026, 6, 14, 12, 0, 0, 0, IST);
        assertFalse(calculationService.isBusinessTime(sun.toInstant(), GLOBAL_SCHEDULE));
    }

    @Test
    @DisplayName("BC-07: Seeded holiday on calendar day returns false")
    void testHolidayReturnsFalse() {
        // 2026-01-01 is Thursday New Year's Day (seeded in CAL-GLOBAL-2026)
        ZonedDateTime holiday = ZonedDateTime.of(2026, 1, 1, 11, 0, 0, 0, IST);
        assertFalse(calculationService.isBusinessTime(holiday.toInstant(), GLOBAL_SCHEDULE));
    }

    @Test
    @DisplayName("BC-08: Recurring annual holiday matched across years")
    void testRecurringAnnualHolidayAcrossYears() {
        // 2027-12-25 is Christmas (recurring annual holiday)
        ZonedDateTime xmas2027 = ZonedDateTime.of(2027, 12, 25, 12, 0, 0, 0, IST);
        assertFalse(calculationService.isBusinessTime(xmas2027.toInstant(), GLOBAL_SCHEDULE));
    }

    // =========================================================================
    // Boundary Conditions 9 to 15: calculateBusinessMinutesBetween Tests
    // =========================================================================

    @Test
    @DisplayName("BC-09: Single business day elapsed minutes (Mon 10:00 to 12:00 -> 120 mins)")
    void testSameDayElapsedMinutes() {
        Instant start = ZonedDateTime.of(2026, 6, 8, 10, 0, 0, 0, IST).toInstant();
        Instant end = ZonedDateTime.of(2026, 6, 8, 12, 0, 0, 0, IST).toInstant();

        long minutes = calculationService.calculateBusinessMinutesBetween(start, end, GLOBAL_SCHEDULE);
        assertEquals(120, minutes);
    }

    @Test
    @DisplayName("BC-10: Spanning pre-opening non-operating hours (Mon 07:00 to 11:00 -> 120 mins)")
    void testPreOpeningElapsedMinutes() {
        Instant start = ZonedDateTime.of(2026, 6, 8, 7, 0, 0, 0, IST).toInstant();
        Instant end = ZonedDateTime.of(2026, 6, 8, 11, 0, 0, 0, IST).toInstant();

        // 07:00 to 09:00 excluded, 09:00 to 11:00 included -> 120 mins
        long minutes = calculationService.calculateBusinessMinutesBetween(start, end, GLOBAL_SCHEDULE);
        assertEquals(120, minutes);
    }

    @Test
    @DisplayName("BC-11: Spanning post-closing non-operating hours (Mon 16:00 to 20:00 -> 120 mins)")
    void testPostClosingElapsedMinutes() {
        Instant start = ZonedDateTime.of(2026, 6, 8, 16, 0, 0, 0, IST).toInstant();
        Instant end = ZonedDateTime.of(2026, 6, 8, 20, 0, 0, 0, IST).toInstant();

        // 16:00 to 18:00 included, 18:00 to 20:00 excluded -> 120 mins
        long minutes = calculationService.calculateBusinessMinutesBetween(start, end, GLOBAL_SCHEDULE);
        assertEquals(120, minutes);
    }

    @Test
    @DisplayName("BC-12: Spanning overnight non-operating hours (Mon 17:00 to Tue 10:00 -> 120 mins)")
    void testOvernightElapsedMinutes() {
        Instant start = ZonedDateTime.of(2026, 6, 8, 17, 0, 0, 0, IST).toInstant();
        Instant end = ZonedDateTime.of(2026, 6, 9, 10, 0, 0, 0, IST).toInstant();

        // Mon 17:00 to 18:00 (60 mins) + overnight excluded + Tue 09:00 to 10:00 (60 mins) = 120 mins
        long minutes = calculationService.calculateBusinessMinutesBetween(start, end, GLOBAL_SCHEDULE);
        assertEquals(120, minutes);
    }

    @Test
    @DisplayName("BC-13: Spanning weekend (Fri 17:00 to Mon 10:00 -> 120 mins)")
    void testSpanningWeekendElapsedMinutes() {
        // 2026-06-12 is Friday, 2026-06-15 is Monday
        Instant start = ZonedDateTime.of(2026, 6, 12, 17, 0, 0, 0, IST).toInstant();
        Instant end = ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, IST).toInstant();

        // Fri 17:00-18:00 (60 mins) + Sat/Sun (0 mins) + Mon 09:00-10:00 (60 mins) = 120 mins
        long minutes = calculationService.calculateBusinessMinutesBetween(start, end, GLOBAL_SCHEDULE);
        assertEquals(120, minutes);
    }

    @Test
    @DisplayName("BC-14: Spanning holiday (Thu 17:00 to Mon 10:00 when Friday is a holiday -> 120 mins)")
    void testSpanningHolidayElapsedMinutes() {
        // Create custom schedule with holiday on Friday 2026-06-19
        HolidayCalendarDto cal = scheduleService.createHolidayCalendar(CreateCalendarRequest.builder()
                .name("Holiday Cal")
                .timezone("Asia/Kolkata")
                .holidays(List.of(HolidayEntryDto.builder()
                        .holidayDate(LocalDate.of(2026, 6, 19))
                        .name("Friday Holiday")
                        .recurringAnnual(false)
                        .build()))
                .build(), "TEST");

        BusinessScheduleDto sched = scheduleService.createSchedule(CreateScheduleRequest.builder()
                .name("Sched with Holiday")
                .timezone("Asia/Kolkata")
                .holidayCalendarId(cal.getId())
                .operatingPeriods(List.of(
                        OperatingPeriodDto.builder().dayOfWeek(DayOfWeek.THURSDAY).startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(18, 0)).build(),
                        OperatingPeriodDto.builder().dayOfWeek(DayOfWeek.FRIDAY).startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(18, 0)).build(),
                        OperatingPeriodDto.builder().dayOfWeek(DayOfWeek.MONDAY).startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(18, 0)).build()
                ))
                .build(), "TEST");

        Instant start = ZonedDateTime.of(2026, 6, 18, 17, 0, 0, 0, IST).toInstant(); // Thu
        Instant end = ZonedDateTime.of(2026, 6, 22, 10, 0, 0, 0, IST).toInstant();   // Mon

        // Thu 17:00-18:00 (60 mins) + Fri holiday (0 mins) + Weekend (0 mins) + Mon 09:00-10:00 (60 mins) = 120 mins
        long minutes = calculationService.calculateBusinessMinutesBetween(start, end, sched.getId());
        assertEquals(120, minutes);
    }

    @Test
    @DisplayName("BC-15: Split shifts with lunch break (09:00-12:30 and 13:30-18:00; test 12:00 to 14:00 -> 60 mins)")
    void testSplitShiftLunchBreak() {
        BusinessScheduleDto splitSched = scheduleService.createSchedule(CreateScheduleRequest.builder()
                .name("Split Shift Schedule")
                .timezone("Asia/Kolkata")
                .operatingPeriods(List.of(
                        OperatingPeriodDto.builder().dayOfWeek(DayOfWeek.TUESDAY).startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(12, 30)).build(),
                        OperatingPeriodDto.builder().dayOfWeek(DayOfWeek.TUESDAY).startTime(LocalTime.of(13, 30)).endTime(LocalTime.of(18, 0)).build()
                ))
                .build(), "TEST");

        Instant start = ZonedDateTime.of(2026, 6, 9, 12, 0, 0, 0, IST).toInstant();
        Instant end = ZonedDateTime.of(2026, 6, 9, 14, 0, 0, 0, IST).toInstant();

        // 12:00 to 12:30 (30 mins) + lunch break 12:30-13:30 (0 mins) + 13:30 to 14:00 (30 mins) = 60 mins
        long minutes = calculationService.calculateBusinessMinutesBetween(start, end, splitSched.getId());
        assertEquals(60, minutes);
    }

    // =========================================================================
    // Boundary Conditions 16 to 22: addBusinessMinutes Tests
    // =========================================================================

    @Test
    @DisplayName("BC-16: Add business minutes within same day (Mon 10:00 + 120 mins -> Mon 12:00)")
    void testAddBusinessMinutesSameDay() {
        Instant start = ZonedDateTime.of(2026, 6, 8, 10, 0, 0, 0, IST).toInstant();
        Instant target = calculationService.addBusinessMinutes(start, 120, GLOBAL_SCHEDULE);

        ZonedDateTime targetZdt = target.atZone(IST);
        assertEquals(LocalDate.of(2026, 6, 8), targetZdt.toLocalDate());
        assertEquals(LocalTime.of(12, 0), targetZdt.toLocalTime());
    }

    @Test
    @DisplayName("BC-17: Add business minutes rolling over to next day (Mon 17:00 + 120 mins -> Tue 10:00)")
    void testAddBusinessMinutesRollOverNextDay() {
        Instant start = ZonedDateTime.of(2026, 6, 8, 17, 0, 0, 0, IST).toInstant();
        Instant target = calculationService.addBusinessMinutes(start, 120, GLOBAL_SCHEDULE);

        ZonedDateTime targetZdt = target.atZone(IST);
        assertEquals(LocalDate.of(2026, 6, 9), targetZdt.toLocalDate());
        assertEquals(LocalTime.of(10, 0), targetZdt.toLocalTime());
    }

    @Test
    @DisplayName("BC-18: Add business minutes rolling over weekend (Fri 17:00 + 120 mins -> Mon 10:00)")
    void testAddBusinessMinutesRollOverWeekend() {
        Instant start = ZonedDateTime.of(2026, 6, 12, 17, 0, 0, 0, IST).toInstant(); // Friday
        Instant target = calculationService.addBusinessMinutes(start, 120, GLOBAL_SCHEDULE);

        ZonedDateTime targetZdt = target.atZone(IST);
        assertEquals(LocalDate.of(2026, 6, 15), targetZdt.toLocalDate()); // Monday
        assertEquals(LocalTime.of(10, 0), targetZdt.toLocalTime());
    }

    @Test
    @DisplayName("BC-19: Add business minutes starting on a weekend advances to Monday 09:00 + duration")
    void testAddBusinessMinutesStartingOnWeekend() {
        // Saturday 2026-06-13 14:00 IST + 60 minutes
        Instant satStart = ZonedDateTime.of(2026, 6, 13, 14, 0, 0, 0, IST).toInstant();
        Instant target = calculationService.addBusinessMinutes(satStart, 60, GLOBAL_SCHEDULE);

        ZonedDateTime targetZdt = target.atZone(IST);
        assertEquals(LocalDate.of(2026, 6, 15), targetZdt.toLocalDate()); // Monday
        assertEquals(LocalTime.of(10, 0), targetZdt.toLocalTime()); // 09:00 + 60 mins = 10:00
    }

    @Test
    @DisplayName("BC-20: Add business minutes landing exactly on closing boundary (Mon 16:00 + 120 mins -> Mon 18:00)")
    void testAddBusinessMinutesLandingOnClosingBoundary() {
        Instant start = ZonedDateTime.of(2026, 6, 8, 16, 0, 0, 0, IST).toInstant();
        Instant target = calculationService.addBusinessMinutes(start, 120, GLOBAL_SCHEDULE);

        ZonedDateTime targetZdt = target.atZone(IST);
        assertEquals(LocalDate.of(2026, 6, 8), targetZdt.toLocalDate());
        assertEquals(LocalTime.of(18, 0), targetZdt.toLocalTime());
    }

    @Test
    @DisplayName("BC-21: Month boundary and year boundary transitions")
    void testMonthAndYearBoundaryTransitions() {
        // Jan 30, 2026 (Friday) 17:00 IST + 120 mins -> rolls over weekend to Feb 2, 2026 (Monday) 10:00 IST
        Instant jan30 = ZonedDateTime.of(2026, 1, 30, 17, 0, 0, 0, IST).toInstant();
        Instant febResult = calculationService.addBusinessMinutes(jan30, 120, GLOBAL_SCHEDULE);

        ZonedDateTime febZdt = febResult.atZone(IST);
        assertEquals(LocalDate.of(2026, 2, 2), febZdt.toLocalDate());
        assertEquals(LocalTime.of(10, 0), febZdt.toLocalTime());

        // Dec 31, 2026 (Thursday) 17:00 IST + 120 mins
        // Note: Jan 1, 2027 (Friday) is New Year's Day (holiday). So it skips Friday, Sat, Sun -> rolls over to Jan 4, 2027 (Monday) 10:00 IST!
        Instant dec31 = ZonedDateTime.of(2026, 12, 31, 17, 0, 0, 0, IST).toInstant();
        Instant janResult = calculationService.addBusinessMinutes(dec31, 120, GLOBAL_SCHEDULE);

        ZonedDateTime janZdt = janResult.atZone(IST);
        assertEquals(LocalDate.of(2027, 1, 4), janZdt.toLocalDate());
        assertEquals(LocalTime.of(10, 0), janZdt.toLocalTime());
    }

    @Test
    @DisplayName("BC-22: Daylight Saving Time transition awareness (America/New_York schedule)")
    void testDaylightSavingTimeTransition() {
        // US Eastern Standard Business Schedule (Mon-Fri 09:00-17:00 EST/EDT)
        // Spring forward 2026 occurred on Sunday March 8, 2026.
        // On Friday March 6, 2026 16:00 EST + 120 mins -> Mon March 9, 2026 10:00 EDT
        Instant friBeforeDst = ZonedDateTime.of(2026, 3, 6, 16, 0, 0, 0, US_EASTERN).toInstant();
        Instant monAfterDst = calculationService.addBusinessMinutes(friBeforeDst, 120, "SCHED-US-STANDARD");

        ZonedDateTime monZdt = monAfterDst.atZone(US_EASTERN);
        assertEquals(LocalDate.of(2026, 3, 9), monZdt.toLocalDate());
        assertEquals(LocalTime.of(10, 0), monZdt.toLocalTime());
    }
}


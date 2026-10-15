package com.hyrrapp.modules.company;

import com.hyrrapp.modules.company.entity.VerificationSlaDurationType;
import com.hyrrapp.modules.company.entity.VerificationSlaPolicy;
import com.hyrrapp.modules.company.entity.VerificationSlaStatus;
import com.hyrrapp.modules.company.service.VerificationSlaCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 20: Verification SLA Calculator Unit Tests")
public class VerificationSlaCalculatorTest {

    private VerificationSlaCalculator calculator;
    private VerificationSlaPolicy calendarPolicy;
    private VerificationSlaPolicy businessHoursPolicy;

    @BeforeEach
    void setUp() {
        calculator = new VerificationSlaCalculator();

        calendarPolicy = VerificationSlaPolicy.builder()
                .name("Standard 24h Policy")
                .targetDurationHours(24)
                .durationType(VerificationSlaDurationType.CALENDAR_HOURS)
                .reminderThresholdHours(6)
                .escalationThresholdHours(0)
                .businessHoursStart(9)
                .businessHoursEnd(18)
                .build();

        businessHoursPolicy = VerificationSlaPolicy.builder()
                .name("Business Hours 8h Policy")
                .targetDurationHours(8)
                .durationType(VerificationSlaDurationType.BUSINESS_HOURS)
                .businessHoursStart(9)
                .businessHoursEnd(18)
                .reminderThresholdHours(2)
                .escalationThresholdHours(0)
                .build();
    }

    @Test
    @DisplayName("Should correctly calculate calendar hours deadline")
    void testCalendarHoursDeadlineCalculation() {
        LocalDateTime start = LocalDateTime.of(2026, 10, 15, 10, 0); // Thursday 10:00
        LocalDateTime deadline = calculator.calculateDeadline(start, calendarPolicy);

        assertEquals(LocalDateTime.of(2026, 10, 16, 10, 0), deadline);
    }

    @Test
    @DisplayName("Should correctly calculate business hours deadline within same day")
    void testBusinessHoursDeadlineSameDay() {
        // Thursday 10:00, 8 business hours -> ends same day Thursday at 18:00
        LocalDateTime start = LocalDateTime.of(2026, 10, 15, 10, 0);
        LocalDateTime deadline = calculator.calculateDeadline(start, businessHoursPolicy);

        assertEquals(LocalDateTime.of(2026, 10, 15, 18, 0), deadline);
    }

    @Test
    @DisplayName("Should correctly advance start time to 9:00 AM if started before business hours")
    void testBusinessHoursStartedBeforeOpen() {
        // Thursday 07:30 -> starts Thursday 09:00, +8 hours -> finishes Thursday 17:00
        LocalDateTime start = LocalDateTime.of(2026, 10, 15, 7, 30);
        LocalDateTime deadline = calculator.calculateDeadline(start, businessHoursPolicy);

        assertEquals(LocalDateTime.of(2026, 10, 15, 17, 0), deadline);
    }

    @Test
    @DisplayName("Should skip weekends during business hours calculation")
    void testBusinessHoursSpanningWeekend() {
        // Friday 15:00. Business day ends at 18:00 (3 hours consumed on Friday).
        // 5 hours remaining. Saturday & Sunday skipped.
        // Monday starts at 09:00 + 5 hours -> Monday 14:00.
        LocalDateTime start = LocalDateTime.of(2026, 10, 16, 15, 0); // Friday 15:00
        LocalDateTime deadline = calculator.calculateDeadline(start, businessHoursPolicy);

        assertEquals(LocalDateTime.of(2026, 10, 19, 14, 0), deadline); // Monday 14:00
    }

    @Test
    @DisplayName("Should advance to Monday 9:00 AM if submitted on Saturday or Sunday")
    void testBusinessHoursSubmittedOnWeekend() {
        // Saturday 12:00 -> effective start Monday 09:00 + 8h -> Monday 17:00
        LocalDateTime start = LocalDateTime.of(2026, 10, 17, 12, 0); // Saturday
        LocalDateTime deadline = calculator.calculateDeadline(start, businessHoursPolicy);

        assertEquals(LocalDateTime.of(2026, 10, 19, 17, 0), deadline); // Monday 17:00
    }

    @Test
    @DisplayName("Should correctly calculate remaining and overdue minutes")
    void testRemainingAndOverdueMinutes() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 15, 12, 0);
        LocalDateTime futureDeadline = LocalDateTime.of(2026, 10, 15, 14, 30); // 150 min remaining
        LocalDateTime pastDeadline = LocalDateTime.of(2026, 10, 15, 10, 45); // 75 min overdue

        assertEquals(150, calculator.calculateRemainingMinutes(now, futureDeadline));
        assertEquals(0, calculator.calculateOverdueMinutes(now, futureDeadline));

        assertEquals(0, calculator.calculateRemainingMinutes(now, pastDeadline));
        assertEquals(75, calculator.calculateOverdueMinutes(now, pastDeadline));
    }

    @Test
    @DisplayName("Should classify SLA status as ON_TRACK when well before deadline")
    void testDetermineStatusOnTrack() {
        LocalDateTime deadline = LocalDateTime.of(2026, 10, 16, 10, 0); // 24h total
        LocalDateTime now = LocalDateTime.of(2026, 10, 15, 14, 0); // 20h remaining (> 6h threshold)

        VerificationSlaStatus status = calculator.determineStatus(now, deadline, 6, false, false, false);
        assertEquals(VerificationSlaStatus.ON_TRACK, status);
    }

    @Test
    @DisplayName("Should classify SLA status as APPROACHING_DEADLINE when within reminder threshold")
    void testDetermineStatusApproaching() {
        LocalDateTime deadline = LocalDateTime.of(2026, 10, 16, 10, 0);
        LocalDateTime now = LocalDateTime.of(2026, 10, 16, 6, 0); // 4h remaining (<= 6h threshold)

        VerificationSlaStatus status = calculator.determineStatus(now, deadline, 6, false, false, false);
        assertEquals(VerificationSlaStatus.APPROACHING_DEADLINE, status);
    }

    @Test
    @DisplayName("Should classify SLA status as OVERDUE when now is past deadline")
    void testDetermineStatusOverdue() {
        LocalDateTime deadline = LocalDateTime.of(2026, 10, 16, 10, 0);
        LocalDateTime now = LocalDateTime.of(2026, 10, 16, 10, 15); // 15 min past

        VerificationSlaStatus status = calculator.determineStatus(now, deadline, 6, false, false, false);
        assertEquals(VerificationSlaStatus.OVERDUE, status);
    }

    @Test
    @DisplayName("Should correctly format remaining and overdue durations")
    void testFormatDuration() {
        assertEquals("45m", calculator.formatDuration(45));
        assertEquals("3h 15m", calculator.formatDuration(195));
        assertEquals("2d 4h", calculator.formatDuration(2880 + 240));
        assertEquals("0m", calculator.formatDuration(0));
        assertEquals("0m", calculator.formatDuration(-10));
    }
}

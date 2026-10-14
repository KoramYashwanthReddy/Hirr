package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.featureflag.service.impl.FeatureScheduleTimeServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeatureScheduleTimeServiceTest {

    private FeatureScheduleTimeService timeService;
    private Clock fixedClock;

    @BeforeEach
    void setUp() {
        // Fix clock at 2026-10-15T12:00:00Z
        Instant fixedInstant = Instant.parse("2026-10-15T12:00:00Z");
        fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC);
        timeService = new FeatureScheduleTimeServiceImpl(fixedClock);
    }

    @Test
    @DisplayName("Timezone - Validates and resolves known timezone identifiers")
    void testValidTimezones() {
        ZoneId ist = timeService.validateAndResolveZoneId("Asia/Kolkata");
        assertThat(ist).isEqualTo(ZoneId.of("Asia/Kolkata"));

        ZoneId ny = timeService.validateAndResolveZoneId("America/New_York");
        assertThat(ny).isEqualTo(ZoneId.of("America/New_York"));

        ZoneId utc = timeService.validateAndResolveZoneId("UTC");
        assertThat(utc).isEqualTo(ZoneId.of("UTC"));
    }

    @Test
    @DisplayName("Timezone - Rejects invalid or blank timezone identifiers")
    void testInvalidTimezones() {
        assertThatThrownBy(() -> timeService.validateAndResolveZoneId("Invalid/Unknown_Zone"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid or unsupported timezone identifier");

        assertThatThrownBy(() -> timeService.validateAndResolveZoneId(""))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Timezone identifier is required");
    }

    @Test
    @DisplayName("Time - Converts local datetime to UTC Instant properly")
    void testResolveScheduledInstant() {
        // 2026-10-20 17:30:00 in Asia/Kolkata (+05:30) is 2026-10-20 12:00:00 UTC
        Instant instant = timeService.resolveScheduledInstant(null, "2026-10-20T17:30:00", "Asia/Kolkata");
        assertThat(instant).isEqualTo(Instant.parse("2026-10-20T12:00:00Z"));
    }

    @Test
    @DisplayName("DST - Rejects nonexistent local time during DST spring forward gap")
    void testNonexistentTimeDuringDstSpringForward() {
        // In America/New_York on 2026-03-08, clocks jump from 02:00 to 03:00.
        // 02:30:00 does not exist!
        assertThatThrownBy(() -> timeService.resolveScheduledInstant(null, "2026-03-08T02:30:00", "America/New_York"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Daylight Saving Time forward transition");
    }

    @Test
    @DisplayName("DST - Resolves ambiguous local time during DST fall back transition consistently")
    void testAmbiguousTimeDuringDstFallBack() {
        // In America/New_York on 2026-11-01, clocks repeat 01:00 to 02:00.
        // 01:30:00 is ambiguous but resolved safely without throwing.
        Instant instant = timeService.resolveScheduledInstant(null, "2026-11-01T01:30:00", "America/New_York");
        assertThat(instant).isNotNull();
    }

    @Test
    @DisplayName("Time - Rejects past scheduled execution time")
    void testRejectPastScheduledTime() {
        // fixedClock is at 2026-10-15T12:00:00Z
        Instant past = Instant.parse("2026-10-15T11:59:59Z");
        assertThatThrownBy(() -> timeService.validateFutureTime(past, "UTC"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("must be in the future");
    }

    @Test
    @DisplayName("Time - Accepts valid future scheduled execution time")
    void testAcceptFutureScheduledTime() {
        Instant future = Instant.parse("2026-10-15T12:05:00Z");
        // should not throw
        timeService.validateFutureTime(future, "UTC");
    }
}

package com.hyrrapp.common.contract.effectivepermission;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AssignmentValidityTest {
    @Test void boundedIntervalIncludesStartAndExcludesEnd() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        Instant end = start.plusSeconds(60);
        assertFalse(AssignmentValidity.contains(start, end, start.minusNanos(1)));
        assertTrue(AssignmentValidity.contains(start, end, start));
        assertTrue(AssignmentValidity.contains(start, end, end.minusNanos(1)));
        assertFalse(AssignmentValidity.contains(start, end, end));
        assertFalse(AssignmentValidity.contains(start, end, end.plusNanos(1)));
    }

    @Test void invalidIntervalsDoNotContribute() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        assertFalse(AssignmentValidity.contains(null, now, now));
        assertFalse(AssignmentValidity.contains(now, now, now));
        assertFalse(AssignmentValidity.contains(now, now.minusSeconds(1), now));
        assertTrue(AssignmentValidity.contains(now, null, now));
    }
}

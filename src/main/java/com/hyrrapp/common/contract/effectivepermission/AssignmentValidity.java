package com.hyrrapp.common.contract.effectivepermission;

import java.time.Instant;

/** Half-open assignment validity; null end represents an existing permanent assignment. */
final class AssignmentValidity {
    private AssignmentValidity() { }

    static boolean contains(Instant start, Instant end, Instant now) {
        return start != null && now != null && (end == null || end.isAfter(start))
                && !now.isBefore(start) && (end == null || now.isBefore(end));
    }
}

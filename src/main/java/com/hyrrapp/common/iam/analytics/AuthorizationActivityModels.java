package com.hyrrapp.common.iam.analytics;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class AuthorizationActivityModels {
    private AuthorizationActivityModels() { }

    public record OutcomeCount(String outcome, long count) { }
    public record DailyCount(LocalDate day, long allowed, long denied, long other) { }
    public record SourceCount(String sourceComponent, long count) { }

    public record ActivityResponse(
            Long companyId,
            Instant fromTime,
            Instant toTime,
            String coverageStatus,
            long recordedAuthorizationEvents,
            long allowed,
            long denied,
            long other,
            Instant latestRecordedAt,
            List<OutcomeCount> outcomes,
            List<DailyCount> daily,
            List<SourceCount> sources
    ) { }
}

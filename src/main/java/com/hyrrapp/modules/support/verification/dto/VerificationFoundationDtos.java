package com.hyrrapp.modules.support.verification.dto;

import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class VerificationFoundationDtos {
    private VerificationFoundationDtos() { }

    public record Check(String checkId, String category, String status, String evidence, String remediationModule) { }
    public record Summary(String environmentId, String profile, String overallStatus, List<Check> checks,
                          Map<String, String> commands, Instant assessedAt, long persistedRuns) { }
    public record Run(String runId, String environmentId, String status, String triggeredBy, String summary,
                      Instant startedAt, Instant completedAt, List<Check> checks) { }
    public record AssessmentRequest(@Size(max = 200) String requestedReason) { }
}

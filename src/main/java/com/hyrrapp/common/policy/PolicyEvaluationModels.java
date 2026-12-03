package com.hyrrapp.common.policy;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class PolicyEvaluationModels {
    private PolicyEvaluationModels() { }

    public enum Outcome { ALLOW, DENY, INDETERMINATE }

    public record Request(
            String principalId,
            Long tenantId,
            String resourceType,
            String resourceId,
            String action,
            boolean baselineAuthorized,
            Map<String, String> attributes,
            Instant evaluatedAt) { }

    public record Trace(String policyId, boolean applicable, boolean matched, String reasonCode) { }
    public record Decision(Outcome enforcedOutcome, Outcome candidateOutcome, String reasonCode,
                           List<Trace> traces, Instant evaluatedAt) { }
}

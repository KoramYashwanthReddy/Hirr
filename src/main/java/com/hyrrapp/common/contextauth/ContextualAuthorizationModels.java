package com.hyrrapp.common.contextauth;

import java.time.Instant;
import java.time.Duration;
import java.util.List;

/** Context signals only restrict an eligible operation; they are never grants. */
public final class ContextualAuthorizationModels {
    private ContextualAuthorizationModels() { }

    public enum Assurance { NONE, PASSWORD, MFA, PHISHING_RESISTANT }
    public enum Outcome { DENY, STEP_UP_REQUIRED, ALLOW }

    public record SecurityContext(
            Long principalId,
            Long tenantId,
            String sessionId,
            String resourceType,
            String resourceId,
            String operation,
            boolean baselineAuthorized,
            boolean trustedTenant,
            Assurance assurance,
            Instant authenticatedAt,
            boolean trustedDevice,
            boolean approvedNetwork,
            int riskScore,
            String transactionDigest,
            Instant evaluatedAt) { }

    public record Requirement(
            String operation,
            Assurance minimumAssurance,
            Duration maximumAuthenticationAge,
            boolean trustedDeviceRequired,
            boolean approvedNetworkRequired,
            int maximumRiskScore,
            boolean transactionBindingRequired) { }

    public record Decision(Outcome outcome, String reasonCode, List<String> obligations, Instant evaluatedAt) { }
}

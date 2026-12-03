package com.hyrrapp.common.contextauth;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.hyrrapp.common.contextauth.ContextualAuthorizationModels.*;

/** Stateless, deterministic restriction evaluator for protected operation boundaries. */
public final class ContextualAuthorizationEvaluator {
    public Decision evaluate(SecurityContext context, Requirement requirement, Instant now) {
        Instant evaluatedAt = now == null ? Instant.now() : now;
        if (context == null || requirement == null) return deny("CONTEXT_UNAVAILABLE", evaluatedAt);
        if (!context.baselineAuthorized()) return deny("BASELINE_AUTHORIZATION_DENIED", evaluatedAt);
        if (!context.trustedTenant()) return deny("TENANT_CONTEXT_UNTRUSTED", evaluatedAt);
        if (context.riskScore() < 0 || context.riskScore() > 100 || context.riskScore() > requirement.maximumRiskScore()) {
            return deny("RISK_THRESHOLD_EXCEEDED", evaluatedAt);
        }
        if (requirement.approvedNetworkRequired() && !context.approvedNetwork()) return deny("NETWORK_NOT_APPROVED", evaluatedAt);
        if (requirement.transactionBindingRequired() && (context.transactionDigest() == null || context.transactionDigest().isBlank())) {
            return deny("TRANSACTION_BINDING_MISSING", evaluatedAt);
        }
        if (requiresStepUp(context, requirement, evaluatedAt)) {
            return new Decision(Outcome.STEP_UP_REQUIRED, "ASSURANCE_INSUFFICIENT",
                    List.of("Complete an approved step-up method bound to this operation"), evaluatedAt);
        }
        return new Decision(Outcome.ALLOW, "CONTEXT_REQUIREMENTS_SATISFIED", List.of(), evaluatedAt);
    }

    private boolean requiresStepUp(SecurityContext context, Requirement requirement, Instant now) {
        if (context.assurance() == null || context.assurance().ordinal() < requirement.minimumAssurance().ordinal()) return true;
        if (requirement.trustedDeviceRequired() && !context.trustedDevice()) return true;
        Duration maxAge = requirement.maximumAuthenticationAge();
        return maxAge != null && (context.authenticatedAt() == null || context.authenticatedAt().plus(maxAge).isBefore(now));
    }

    private Decision deny(String reason, Instant evaluatedAt) {
        return new Decision(Outcome.DENY, reason, List.of(), evaluatedAt);
    }
}

package com.hyrrapp.common.contextauth;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static com.hyrrapp.common.contextauth.ContextualAuthorizationModels.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ContextualAuthorizationEvaluatorTest {
    private final ContextualAuthorizationEvaluator evaluator = new ContextualAuthorizationEvaluator();
    private final Instant now = Instant.parse("2026-12-01T12:00:00Z");
    private final Requirement requirement = new Requirement("iam.role.assign", Assurance.MFA, Duration.ofMinutes(15), true, true, 30, true);

    @Test
    void contextCannotGrantMissingBaselinePermission() {
        Decision decision = evaluator.evaluate(context(false, Assurance.PHISHING_RESISTANT, 10), requirement, now);
        assertEquals(Outcome.DENY, decision.outcome());
        assertEquals("BASELINE_AUTHORIZATION_DENIED", decision.reasonCode());
    }

    @Test
    void highRiskContextFailsClosedBeforeStepUp() {
        Decision decision = evaluator.evaluate(context(true, Assurance.NONE, 31), requirement, now);
        assertEquals(Outcome.DENY, decision.outcome());
        assertEquals("RISK_THRESHOLD_EXCEEDED", decision.reasonCode());
    }

    @Test
    void insufficientAssuranceRequestsScopedStepUp() {
        Decision decision = evaluator.evaluate(context(true, Assurance.PASSWORD, 10), requirement, now);
        assertEquals(Outcome.STEP_UP_REQUIRED, decision.outcome());
    }

    private SecurityContext context(boolean baselineAuthorized, Assurance assurance, int riskScore) {
        return new SecurityContext(7L, 9L, "session-1", "role", "1", "iam.role.assign", baselineAuthorized, true,
                assurance, now.minus(Duration.ofMinutes(5)), true, true, riskScore, "digest", now);
    }
}

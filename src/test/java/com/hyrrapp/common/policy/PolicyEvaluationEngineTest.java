package com.hyrrapp.common.policy;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static com.hyrrapp.common.policy.PolicyEvaluationModels.*;
import static com.hyrrapp.common.policy.PolicyRegistryModels.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PolicyEvaluationEngineTest {
    private final PolicyEvaluationEngine engine = new PolicyEvaluationEngine();
    private final Request request = new Request("7", 9L, "role", "1", "assign", true, Map.of(), Instant.EPOCH);

    @Test
    void explicitDenyHasPrecedenceOverPermit() {
        Decision result = engine.evaluate(request, List.of(policy("permit", Effect.PERMIT), policy("deny", Effect.DENY)));
        assertEquals(Outcome.DENY, result.enforcedOutcome());
        assertEquals("EXPLICIT_POLICY_DENY", result.reasonCode());
    }

    @Test
    void policyCandidateCannotGrantAccessBeforeDeploymentAuthorityExists() {
        Decision result = engine.evaluate(request, List.of(policy("permit", Effect.PERMIT)));
        assertEquals(Outcome.ALLOW, result.candidateOutcome());
        assertEquals(Outcome.DENY, result.enforcedOutcome());
        assertEquals("POLICY_DEPLOYMENT_NOT_AUTHORIZED", result.reasonCode());
    }

    private Definition policy(String id, Effect effect) {
        return new Definition(id, "iam", id, Scope.COMPANY, 9L, Classification.AUTHORIZATION, effect,
                Map.of("resourceType", "role", "action", "assign"), List.of(), List.of(), Lifecycle.VALIDATED, 1);
    }
}

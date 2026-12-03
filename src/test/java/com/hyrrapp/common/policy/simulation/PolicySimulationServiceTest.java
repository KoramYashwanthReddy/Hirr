package com.hyrrapp.common.policy.simulation;

import com.hyrrapp.common.policy.PolicyEvaluationEngine;
import com.hyrrapp.common.policy.PolicyRegistryModels.Classification;
import com.hyrrapp.common.policy.PolicyRegistryModels.Definition;
import com.hyrrapp.common.policy.PolicyRegistryModels.Effect;
import com.hyrrapp.common.policy.PolicyRegistryModels.Lifecycle;
import com.hyrrapp.common.policy.PolicyRegistryModels.Scope;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PolicySimulationServiceTest {
    private final PolicySimulationService service = new PolicySimulationService(new PolicyEvaluationEngine(),
            (caller, target, tenant) -> caller.equals("security-admin") && tenant.equals(7L), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

    @Test
    void simulationReportsExpansionButNeverReturnsProductionAuthority() {
        PolicySimulationModels.Result result = service.simulate(request(List.of(), List.of(policy(Effect.PERMIT))));
        assertTrue(result.nonAuthoritative());
        assertEquals(PolicySimulationModels.Impact.ACCESS_EXPANSION, result.impact());
        assertEquals(com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome.DENY, result.proposedDecision().enforcedOutcome());
    }

    @Test
    void simulationRejectsUnauthorizedTargetInspection() {
        PolicySimulationModels.Request request = new PolicySimulationModels.Request("s-1", PolicySimulationModels.Mode.CURRENT,
                "user", "target", 7L, "role", "1", "assign", true, Map.of(), List.of(), List.of(), Instant.EPOCH);
        assertThrows(SecurityException.class, () -> service.simulate(request));
    }

    private PolicySimulationModels.Request request(List<Definition> baseline, List<Definition> proposed) {
        return new PolicySimulationModels.Request("s-1", PolicySimulationModels.Mode.DRAFT, "security-admin", "target", 7L,
                "role", "1", "assign", true, Map.of(), baseline, proposed, Instant.EPOCH);
    }

    private Definition policy(Effect effect) {
        return new Definition("policy-1", "iam", "role-assignment", Scope.COMPANY, 7L, Classification.AUTHORIZATION, effect,
                Map.of("resourceType", "role", "action", "assign"), List.of(), List.of(), Lifecycle.DRAFT, 0);
    }
}

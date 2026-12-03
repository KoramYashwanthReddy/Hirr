package com.hyrrapp.common.iam.delegation;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static com.hyrrapp.common.iam.delegation.DelegationModels.*;

class DelegationAuthorityEvaluatorTest {
    private final DelegationAuthorityEvaluator evaluator = new DelegationAuthorityEvaluator();

    @Test void prerequisite_failure_remains_default_deny_even_for_active_delegation() {
        DelegationEntity delegation = DelegationEntity.builder().id(4L).status(Status.ACTIVE).securityRevision(3)
                .expiresAt(Instant.now().plusSeconds(60)).build();
        Evaluation evaluation = evaluator.evaluate(delegation, false, true);
        assertFalse(evaluation.allowed());
        assertEquals("CANONICAL_DELEGATION_AUTHORITIES_UNAVAILABLE", evaluation.reason());
    }

    @Test void evaluator_never_becomes_a_competing_effective_permission_engine() {
        DelegationEntity delegation = DelegationEntity.builder().id(4L).status(Status.ACTIVE).securityRevision(3)
                .expiresAt(Instant.now().plusSeconds(60)).build();
        Evaluation evaluation = evaluator.evaluate(delegation, true, true);
        assertFalse(evaluation.allowed());
        assertEquals("CANONICAL_EFFECTIVE_PERMISSION_PIPELINE_REQUIRED", evaluation.reason());
    }

    @Test void activation_blockers_remain_present_even_when_dependencies_are_reported_ready() {
        assertTrue(evaluator.activationBlockers(true, true)
                .contains("DELEGATION_ACTIVATION_DISABLED_BY_POLICY_V1_0_0"));
    }
}

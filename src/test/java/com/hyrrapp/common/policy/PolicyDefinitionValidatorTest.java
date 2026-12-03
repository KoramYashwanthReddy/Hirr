package com.hyrrapp.common.policy;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.hyrrapp.common.policy.PolicyRegistryModels.*;
import static org.junit.jupiter.api.Assertions.*;

class PolicyDefinitionValidatorTest {
    private final PolicyDefinitionValidator validator = new PolicyDefinitionValidator();

    @Test
    void companyPolicyRequiresTenantScope() {
        Validation result = validator.validate(policy(Scope.COMPANY, null, List.of()));
        assertFalse(result.valid());
        assertTrue(result.errors().contains("COMPANY_SCOPE_REQUIRES_TENANT"));
    }

    @Test
    void untypedOrUnsupportedConditionIsRejected() {
        Validation result = validator.validate(policy(Scope.PLATFORM, null, List.of(new Condition("risk-score", "script", "return true"))));
        assertFalse(result.valid());
        assertTrue(result.errors().contains("INVALID_CONDITION"));
    }

    @Test
    void validationNeverCreatesAnActivePolicyState() {
        Definition definition = policy(Scope.COMPANY, 9L, List.of(new Condition("device.trusted", "equals", "true")));
        assertEquals(Lifecycle.VALIDATED, validator.validatedLifecycle(definition));
        assertThrows(IllegalArgumentException.class, () -> Lifecycle.valueOf("ACTIVE"));
    }

    private Definition policy(Scope scope, Long tenantId, List<Condition> conditions) {
        return new Definition("policy-1", "security", "device-trust", scope, tenantId, Classification.CONTEXTUAL,
                Effect.REQUIRE_ASSURANCE, Map.of("operation", "iam.role.assign"), conditions, List.of(), Lifecycle.DRAFT, 0);
    }
}

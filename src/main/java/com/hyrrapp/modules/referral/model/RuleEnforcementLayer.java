package com.hyrrapp.modules.referral.model;

/**
 * Architectural layer responsible for enforcing a specific business rule.
 */
public enum RuleEnforcementLayer {
    DATABASE_CONSTRAINT,
    ENTITY_INVARIANT,
    APPLICATION_SERVICE,
    GATEWAY_SECURITY
}


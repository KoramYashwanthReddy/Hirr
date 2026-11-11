package com.hyrrapp.modules.velocity.model;

/**
 * Enforcement scope for velocity limiting policies.
 * Evaluated in strict precedence order:
 * PER_ACCOUNT > PER_LINK > PER_CAMPAIGN > PER_COMPANY > GLOBAL
 */
public enum VelocityPolicyScope {
    PER_ACCOUNT(1),
    PER_LINK(2),
    PER_CAMPAIGN(3),
    PER_COMPANY(4),
    GLOBAL(5);

    private final int precedence;

    VelocityPolicyScope(int precedence) {
        this.precedence = precedence;
    }

    public int getPrecedence() {
        return precedence;
    }
}


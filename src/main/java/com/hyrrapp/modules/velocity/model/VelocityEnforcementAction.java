package com.hyrrapp.modules.velocity.model;

/**
 * Enforcement actions triggered when a velocity rate threshold is exceeded.
 */
public enum VelocityEnforcementAction {
    ALLOW,
    ALLOW_AND_RECORD,
    THROTTLE,
    TEMPORARILY_BLOCK,
    REQUIRE_ADDITIONAL_VERIFICATION,
    REFER_FOR_RISK_ASSESSMENT
}


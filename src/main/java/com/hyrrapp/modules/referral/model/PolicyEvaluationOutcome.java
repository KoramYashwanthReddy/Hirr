package com.hyrrapp.modules.referral.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Result outcome of evaluating a referral campaign or submission against its governing policy.
 */
@Getter
@RequiredArgsConstructor
public enum PolicyEvaluationOutcome {

    ELIGIBLE("Eligible", "Meets all policy criteria and prerequisites.", true),
    INELIGIBLE("Ineligible", "Failed one or more mandatory policy invariants.", false),
    REQUIRES_REVIEW("Requires Review", "Requires manual administrative review or policy approval.", false);

    private final String displayName;
    private final String description;
    private final boolean passed;
}


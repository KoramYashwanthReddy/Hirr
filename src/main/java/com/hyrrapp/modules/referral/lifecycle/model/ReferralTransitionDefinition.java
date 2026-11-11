package com.hyrrapp.modules.referral.lifecycle.model;

import lombok.Builder;
import lombok.Getter;

import java.util.Set;

/**
 * Immutable definition of a registered lifecycle transition.
 */
@Getter
@Builder
public class ReferralTransitionDefinition {
    private final ReferralTransitionId transitionId;
    private final ReferralLifecycleState fromState;
    private final ReferralLifecycleState toState;
    private final Set<String> allowedRoles;
    private final boolean requiresReason;
    private final boolean terminal;
    private final String description;
}


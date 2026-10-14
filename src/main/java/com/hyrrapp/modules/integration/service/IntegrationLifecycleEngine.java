package com.hyrrapp.modules.integration.service;

import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.InvalidLifecycleTransitionException;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Core Integration Lifecycle State Machine Engine.
 * Validates permitted transitions between integration instance lifecycle states.
 */
@Component
public class IntegrationLifecycleEngine {

    private final Map<IntegrationLifecycleState, Set<IntegrationLifecycleState>> permittedTransitions;

    public IntegrationLifecycleEngine() {
        Map<IntegrationLifecycleState, Set<IntegrationLifecycleState>> map = new EnumMap<>(IntegrationLifecycleState.class);

        // DISCOVERED -> NOT_CONFIGURED, CONFIGURING
        map.put(IntegrationLifecycleState.DISCOVERED, Set.of(
                IntegrationLifecycleState.NOT_CONFIGURED,
                IntegrationLifecycleState.CONFIGURING
        ));

        // NOT_CONFIGURED -> CONFIGURING
        map.put(IntegrationLifecycleState.NOT_CONFIGURED, Set.of(
                IntegrationLifecycleState.CONFIGURING
        ));

        // CONFIGURING -> PENDING_AUTHORIZATION, NOT_CONFIGURED, ERROR
        map.put(IntegrationLifecycleState.CONFIGURING, Set.of(
                IntegrationLifecycleState.PENDING_AUTHORIZATION,
                IntegrationLifecycleState.NOT_CONFIGURED,
                IntegrationLifecycleState.ERROR
        ));

        // PENDING_AUTHORIZATION -> CONNECTED, ERROR, CONFIGURING
        map.put(IntegrationLifecycleState.PENDING_AUTHORIZATION, Set.of(
                IntegrationLifecycleState.CONNECTED,
                IntegrationLifecycleState.ERROR,
                IntegrationLifecycleState.CONFIGURING
        ));

        // CONNECTED -> DEGRADED, DISABLED, DISCONNECTING, ERROR
        map.put(IntegrationLifecycleState.CONNECTED, Set.of(
                IntegrationLifecycleState.DEGRADED,
                IntegrationLifecycleState.DISABLED,
                IntegrationLifecycleState.DISCONNECTING,
                IntegrationLifecycleState.ERROR
        ));

        // DEGRADED -> CONNECTED, DISABLED, ERROR, DISCONNECTING
        map.put(IntegrationLifecycleState.DEGRADED, Set.of(
                IntegrationLifecycleState.CONNECTED,
                IntegrationLifecycleState.DISABLED,
                IntegrationLifecycleState.DISCONNECTING,
                IntegrationLifecycleState.ERROR
        ));

        // DISABLED -> CONNECTED, CONFIGURING, DISCONNECTING, DECOMMISSIONED
        map.put(IntegrationLifecycleState.DISABLED, Set.of(
                IntegrationLifecycleState.CONNECTED,
                IntegrationLifecycleState.CONFIGURING,
                IntegrationLifecycleState.DISCONNECTING,
                IntegrationLifecycleState.DECOMMISSIONED
        ));

        // DISCONNECTING -> DISCONNECTED, ERROR
        map.put(IntegrationLifecycleState.DISCONNECTING, Set.of(
                IntegrationLifecycleState.DISCONNECTED,
                IntegrationLifecycleState.ERROR
        ));

        // DISCONNECTED -> CONFIGURING, NOT_CONFIGURED, DECOMMISSIONED
        map.put(IntegrationLifecycleState.DISCONNECTED, Set.of(
                IntegrationLifecycleState.CONFIGURING,
                IntegrationLifecycleState.NOT_CONFIGURED,
                IntegrationLifecycleState.DECOMMISSIONED
        ));

        // DECOMMISSIONED -> Terminal state (no permitted automatic outgoing transitions)
        map.put(IntegrationLifecycleState.DECOMMISSIONED, Set.of());

        // ERROR -> CONFIGURING, DISCONNECTING, CONNECTED, DECOMMISSIONED
        map.put(IntegrationLifecycleState.ERROR, Set.of(
                IntegrationLifecycleState.CONFIGURING,
                IntegrationLifecycleState.DISCONNECTING,
                IntegrationLifecycleState.CONNECTED,
                IntegrationLifecycleState.DECOMMISSIONED
        ));

        this.permittedTransitions = Collections.unmodifiableMap(map);
    }

    /**
     * Check if a transition from current to target state is permissible.
     */
    public boolean isValidTransition(IntegrationLifecycleState current, IntegrationLifecycleState target) {
        if (current == null || target == null) {
            return false;
        }
        if (current == target) {
            return true; // No-op transition
        }
        Set<IntegrationLifecycleState> allowed = permittedTransitions.get(current);
        return allowed != null && allowed.contains(target);
    }

    /**
     * Validate transition and throw InvalidLifecycleTransitionException if illegal.
     */
    public void validateTransition(IntegrationLifecycleState current, IntegrationLifecycleState target) {
        if (!isValidTransition(current, target)) {
            throw new InvalidLifecycleTransitionException(current, target);
        }
    }

    /**
     * Retrieve all permissible next states from the current state.
     */
    public Set<IntegrationLifecycleState> getPermittedTransitions(IntegrationLifecycleState current) {
        if (current == null) {
            return Set.of();
        }
        return permittedTransitions.getOrDefault(current, Set.of());
    }
}

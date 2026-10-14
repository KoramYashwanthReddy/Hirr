package com.hyrrapp.modules.integration.service;

import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.InvalidLifecycleTransitionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IntegrationLifecycleEngineTest {

    private IntegrationLifecycleEngine lifecycleEngine;

    @BeforeEach
    void setUp() {
        lifecycleEngine = new IntegrationLifecycleEngine();
    }

    @Test
    @DisplayName("Valid transition: NOT_CONFIGURED to CONFIGURING is allowed")
    void testNotConfiguredToConfiguring() {
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.NOT_CONFIGURED, IntegrationLifecycleState.CONFIGURING)).isTrue();
        lifecycleEngine.validateTransition(IntegrationLifecycleState.NOT_CONFIGURED, IntegrationLifecycleState.CONFIGURING);
    }

    @Test
    @DisplayName("Invalid transition: NOT_CONFIGURED to CONNECTED must be rejected (no phantom connections)")
    void testNotConfiguredToConnectedRejected() {
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.NOT_CONFIGURED, IntegrationLifecycleState.CONNECTED)).isFalse();
        assertThatThrownBy(() -> lifecycleEngine.validateTransition(IntegrationLifecycleState.NOT_CONFIGURED, IntegrationLifecycleState.CONNECTED))
                .isInstanceOf(InvalidLifecycleTransitionException.class)
                .hasMessageContaining("Invalid integration lifecycle transition from 'NOT_CONFIGURED' to 'CONNECTED'");
    }

    @Test
    @DisplayName("Valid transition: CONFIGURING to PENDING_AUTHORIZATION, ERROR, NOT_CONFIGURED")
    void testConfiguringTransitions() {
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.CONFIGURING, IntegrationLifecycleState.PENDING_AUTHORIZATION)).isTrue();
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.CONFIGURING, IntegrationLifecycleState.ERROR)).isTrue();
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.CONFIGURING, IntegrationLifecycleState.NOT_CONFIGURED)).isTrue();
    }

    @Test
    @DisplayName("Valid transition: PENDING_AUTHORIZATION to CONNECTED after successful auth")
    void testPendingAuthToConnected() {
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.PENDING_AUTHORIZATION, IntegrationLifecycleState.CONNECTED)).isTrue();
    }

    @Test
    @DisplayName("Valid transition: CONNECTED to DISABLED, DEGRADED, DISCONNECTING, ERROR")
    void testConnectedTransitions() {
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.CONNECTED, IntegrationLifecycleState.DISABLED)).isTrue();
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.CONNECTED, IntegrationLifecycleState.DEGRADED)).isTrue();
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.CONNECTED, IntegrationLifecycleState.DISCONNECTING)).isTrue();
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.CONNECTED, IntegrationLifecycleState.ERROR)).isTrue();
    }

    @Test
    @DisplayName("Valid transition: DISABLED to CONNECTED (re-enable) or CONFIGURING or DISCONNECTING")
    void testDisabledTransitions() {
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.DISABLED, IntegrationLifecycleState.CONNECTED)).isTrue();
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.DISABLED, IntegrationLifecycleState.CONFIGURING)).isTrue();
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.DISABLED, IntegrationLifecycleState.DISCONNECTING)).isTrue();
    }

    @Test
    @DisplayName("Valid transition: DISCONNECTING to DISCONNECTED")
    void testDisconnectingToDisconnected() {
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.DISCONNECTING, IntegrationLifecycleState.DISCONNECTED)).isTrue();
    }

    @Test
    @DisplayName("Invalid transition: DISCONNECTED cannot jump directly to CONNECTED")
    void testDisconnectedToConnectedRejected() {
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.DISCONNECTED, IntegrationLifecycleState.CONNECTED)).isFalse();
        assertThatThrownBy(() -> lifecycleEngine.validateTransition(IntegrationLifecycleState.DISCONNECTED, IntegrationLifecycleState.CONNECTED))
                .isInstanceOf(InvalidLifecycleTransitionException.class);
    }

    @Test
    @DisplayName("Idempotent transition: Same state to same state is always permissible")
    void testSameStateTransition() {
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.CONNECTED, IntegrationLifecycleState.CONNECTED)).isTrue();
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.NOT_CONFIGURED, IntegrationLifecycleState.NOT_CONFIGURED)).isTrue();
    }

    @Test
    @DisplayName("Permitted transitions retrieval returns expected set")
    void testGetPermittedTransitions() {
        Set<IntegrationLifecycleState> nextStates = lifecycleEngine.getPermittedTransitions(IntegrationLifecycleState.CONNECTED);
        assertThat(nextStates).containsExactlyInAnyOrder(
                IntegrationLifecycleState.DEGRADED,
                IntegrationLifecycleState.DISABLED,
                IntegrationLifecycleState.DISCONNECTING,
                IntegrationLifecycleState.ERROR
        );
    }

    @Test
    @DisplayName("Null handling: Null current or target state returns false")
    void testNullStateHandling() {
        assertThat(lifecycleEngine.isValidTransition(null, IntegrationLifecycleState.CONNECTED)).isFalse();
        assertThat(lifecycleEngine.isValidTransition(IntegrationLifecycleState.CONNECTED, null)).isFalse();
        assertThat(lifecycleEngine.getPermittedTransitions(null)).isEmpty();
    }
}

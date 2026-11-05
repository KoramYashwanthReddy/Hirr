package com.hyrrapp.search.index.multitenant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 11: Index Lifecycle State Machine & Transition Rules Test")
class IndexLifecycleStateTest {

    @Test
    @DisplayName("Valid Transitions: Proper forward progression through the lifecycle states")
    void testValidTransitions() {
        assertThat(IndexLifecycleState.PLANNED.canTransitionTo(IndexLifecycleState.PROVISIONING)).isTrue();
        assertThat(IndexLifecycleState.PROVISIONING.canTransitionTo(IndexLifecycleState.ACTIVE)).isTrue();
        assertThat(IndexLifecycleState.ACTIVE.canTransitionTo(IndexLifecycleState.DEGRADED)).isTrue();
        assertThat(IndexLifecycleState.ACTIVE.canTransitionTo(IndexLifecycleState.READ_ONLY)).isTrue();
        assertThat(IndexLifecycleState.ACTIVE.canTransitionTo(IndexLifecycleState.MIGRATING)).isTrue();
        assertThat(IndexLifecycleState.ACTIVE.canTransitionTo(IndexLifecycleState.RETIRING)).isTrue();
        assertThat(IndexLifecycleState.RETIRING.canTransitionTo(IndexLifecycleState.RETIRED)).isTrue();
        assertThat(IndexLifecycleState.PROVISIONING.canTransitionTo(IndexLifecycleState.FAILED)).isTrue();
        assertThat(IndexLifecycleState.FAILED.canTransitionTo(IndexLifecycleState.PROVISIONING)).isTrue();
    }

    @Test
    @DisplayName("Illegal Transitions: Direct jumps between incompatible lifecycle states are rejected")
    void testIllegalTransitions() {
        assertThat(IndexLifecycleState.PLANNED.canTransitionTo(IndexLifecycleState.ACTIVE)).isFalse();
        assertThat(IndexLifecycleState.PLANNED.canTransitionTo(IndexLifecycleState.RETIRED)).isFalse();
        assertThat(IndexLifecycleState.RETIRED.canTransitionTo(IndexLifecycleState.ACTIVE)).isFalse();
        assertThat(IndexLifecycleState.READ_ONLY.canTransitionTo(IndexLifecycleState.PROVISIONING)).isFalse();
        assertThat(IndexLifecycleState.RETIRING.canTransitionTo(IndexLifecycleState.PROVISIONING)).isFalse();
    }

    @Test
    @DisplayName("Self Transition: Idempotent state transitions to self are always permitted")
    void testSelfTransition() {
        for (IndexLifecycleState state : IndexLifecycleState.values()) {
            assertThat(state.canTransitionTo(state)).isTrue();
        }
    }

    @Test
    @DisplayName("Capability Flags: Read and write permissions correspond to lifecycle posture")
    void testCapabilityFlags() {
        assertThat(IndexLifecycleState.ACTIVE.isReadPermitted()).isTrue();
        assertThat(IndexLifecycleState.ACTIVE.isWritePermitted()).isTrue();

        assertThat(IndexLifecycleState.READ_ONLY.isReadPermitted()).isTrue();
        assertThat(IndexLifecycleState.READ_ONLY.isWritePermitted()).isFalse();

        assertThat(IndexLifecycleState.RETIRED.isReadPermitted()).isFalse();
        assertThat(IndexLifecycleState.RETIRED.isWritePermitted()).isFalse();

        assertThat(IndexLifecycleState.FAILED.isReadPermitted()).isFalse();
        assertThat(IndexLifecycleState.FAILED.isWritePermitted()).isFalse();
    }
}


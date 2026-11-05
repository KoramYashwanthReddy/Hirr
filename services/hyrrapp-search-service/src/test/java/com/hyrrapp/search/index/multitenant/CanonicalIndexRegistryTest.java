package com.hyrrapp.search.index.multitenant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 11: Canonical Index Registry Test")
class CanonicalIndexRegistryTest {

    private CanonicalIndexRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new CanonicalIndexRegistry();
    }

    @Test
    @DisplayName("Initialization: All 4 managed families are pre-registered in PLANNED state")
    void testInitialization() {
        assertThat(registry.size()).isEqualTo(4);

        for (IndexFamily family : IndexFamily.values()) {
            IndexFamilyMetadata meta = registry.get(family);
            assertThat(meta).isNotNull();
            assertThat(meta.getFamily()).isEqualTo(family);
            assertThat(meta.getLifecycleState()).isEqualTo(IndexLifecycleState.PLANNED);
            assertThat(meta.isStrictDynamicMapping()).isTrue();
            assertThat(meta.getShards()).isEqualTo(1);
            assertThat(meta.getIsolationStrategy()).isEqualTo(TenantIsolationStrategy.SHARED_TENANT_AWARE);
        }
    }

    @Test
    @DisplayName("Target Resolution: Maps physical names and aliases to their canonical family")
    void testResolveTarget() {
        assertThat(registry.resolveTarget("hirrapp_jobs_v1")).isEqualTo(IndexFamily.JOB);
        assertThat(registry.resolveTarget("hirrapp_candidates_read")).isEqualTo(IndexFamily.CANDIDATE);
        assertThat(registry.resolveTarget("hirrapp_companies_write")).isEqualTo(IndexFamily.COMPANY);
        assertThat(registry.resolveTarget("hirrapp_documents_read")).isEqualTo(IndexFamily.DOCUMENT);
    }

    @Test
    @DisplayName("Security Invariant: Rejects unapproved or arbitrary index target strings")
    void testResolveTarget_rejectsUnapprovedTargets() {
        assertThatThrownBy(() -> registry.resolveTarget("arbitrary_unapproved_index"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unapproved or unregistered search index target");

        assertThatThrownBy(() -> registry.resolveTarget("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Index target name must not be blank");
    }

    @Test
    @DisplayName("State Transition: Valid transitions update metadata; illegal transitions fail")
    void testStateTransitions() {
        registry.updateLifecycleState(IndexFamily.JOB, IndexLifecycleState.PROVISIONING, "Starting provisioning");
        assertThat(registry.get(IndexFamily.JOB).getLifecycleState()).isEqualTo(IndexLifecycleState.PROVISIONING);

        registry.updateLifecycleState(IndexFamily.JOB, IndexLifecycleState.ACTIVE, "Provisioning succeeded");
        assertThat(registry.get(IndexFamily.JOB).getLifecycleState()).isEqualTo(IndexLifecycleState.ACTIVE);

        // Attempt illegal transition: ACTIVE -> PLANNED
        assertThatThrownBy(() -> registry.updateLifecycleState(IndexFamily.JOB, IndexLifecycleState.PLANNED, "Invalid jump"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Illegal index lifecycle transition");
    }

    @Test
    @DisplayName("Destructive Safeguard: Destructive operations are strictly barred by default")
    void testDestructiveSafeguard() {
        assertThat(registry.isDestructiveOperationPermitted()).isFalse();

        registry.setDestructiveOperationPermitted(true);
        assertThat(registry.isDestructiveOperationPermitted()).isTrue();

        registry.setDestructiveOperationPermitted(false);
        assertThat(registry.isDestructiveOperationPermitted()).isFalse();
    }
}


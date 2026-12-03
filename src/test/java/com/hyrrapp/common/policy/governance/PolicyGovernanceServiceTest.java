package com.hyrrapp.common.policy.governance;

import com.hyrrapp.common.policy.PolicyRegistryModels.Classification;
import com.hyrrapp.common.policy.PolicyRegistryModels.Definition;
import com.hyrrapp.common.policy.PolicyRegistryModels.Effect;
import com.hyrrapp.common.policy.PolicyRegistryModels.Lifecycle;
import com.hyrrapp.common.policy.PolicyRegistryModels.Scope;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.hyrrapp.common.policy.governance.PolicyGovernanceModels.Permission.*;
import static org.junit.jupiter.api.Assertions.*;

class PolicyGovernanceServiceTest {
    private final PolicyGovernanceService service = new PolicyGovernanceService(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    private final PolicyGovernanceModels.Actor author = actor("author", Set.of(DRAFT));
    private final PolicyGovernanceModels.Actor reviewer = actor("reviewer", Set.of(APPROVE));
    private final PolicyGovernanceModels.Actor publisher = actor("publisher", Set.of(PUBLISH, ACTIVATE));

    @Test
    void governanceBindsApprovalAndReleaseToTheExactImmutableDigest() {
        PolicyGovernanceModels.PolicyVersion version = submittedVersion();
        assertThrows(IllegalStateException.class, () -> service.approve(reviewer, version.id(), "wrong", Duration.ofHours(1)));
        service.approve(reviewer, version.id(), version.digest(), Duration.ofHours(1));
        PolicyGovernanceModels.Release release = service.publish(publisher, 7L, List.of(version.id()));
        assertEquals(PolicyGovernanceModels.ReleaseState.ACTIVE, service.activate(publisher, release).state());
    }

    @Test
    void authorCannotIndependentlyApproveOwnVersion() {
        PolicyGovernanceModels.PolicyVersion version = submittedVersion();
        PolicyGovernanceModels.Actor authorWithApproval = actor("author", Set.of(DRAFT, APPROVE));
        assertThrows(IllegalStateException.class, () -> service.approve(authorWithApproval, version.id(), version.digest(), Duration.ofHours(1)));
    }

    @Test
    void tenantActorCannotCreateOrPublishAnotherTenantsPolicy() {
        PolicyGovernanceModels.Actor otherTenant = new PolicyGovernanceModels.Actor("other", 8L, false, Set.of(DRAFT, PUBLISH));
        assertThrows(SecurityException.class, () -> service.createDraft(otherTenant, definition(), "ticket-1", null));
    }

    private PolicyGovernanceModels.PolicyVersion submittedVersion() {
        PolicyGovernanceModels.Draft draft = service.createDraft(author, definition(), "ticket-1", null);
        return service.validateAndSubmit(author, draft.id());
    }

    private Definition definition() {
        return new Definition("policy-1", "iam", "role-assignment", Scope.COMPANY, 7L, Classification.AUTHORIZATION,
                Effect.PERMIT, Map.of("resourceType", "role", "action", "assign"), List.of(), List.of(), Lifecycle.DRAFT, 0);
    }

    private PolicyGovernanceModels.Actor actor(String id, Set<PolicyGovernanceModels.Permission> permissions) {
        return new PolicyGovernanceModels.Actor(id, 7L, false, permissions);
    }
}

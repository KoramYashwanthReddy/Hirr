package com.hyrrapp.common.policy.governance;

import com.hyrrapp.common.policy.PolicyDefinitionValidator;
import com.hyrrapp.common.policy.PolicyRegistryModels.Definition;
import com.hyrrapp.common.policy.PolicyRegistryModels.Effect;
import com.hyrrapp.common.policy.PolicyRegistryModels.Scope;
import com.hyrrapp.common.policy.PolicyRegistryModels.Validation;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.hyrrapp.common.policy.governance.PolicyGovernanceModels.*;

/**
 * Fail-closed governance authority. The caller must persist its immutable outputs; this class
 * deliberately never makes a draft policy available to the evaluation engine.
 */
public final class PolicyGovernanceService {
    private final PolicyDefinitionValidator validator = new PolicyDefinitionValidator();
    private final Clock clock;
    private final Map<String, Draft> drafts = new HashMap<>();
    private final Map<String, PolicyVersion> versions = new HashMap<>();
    private final Map<String, List<Approval>> approvals = new HashMap<>();
    private final Map<String, Release> releases = new HashMap<>();
    private final Map<Long, Release> activeReleases = new HashMap<>();
    private long releaseSequence;

    public PolicyGovernanceService(Clock clock) {
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    public synchronized Draft createDraft(Actor actor, Definition definition, String justification, String parentVersionId) {
        require(actor, Permission.DRAFT);
        assertScope(actor, definition);
        if (justification == null || justification.isBlank()) throw new IllegalArgumentException("JUSTIFICATION_REQUIRED");
        Instant now = clock.instant();
        Draft draft = new Draft(UUID.randomUUID().toString(), definition, justification, parentVersionId, 0, actor.id(), now, now, false);
        drafts.put(draft.id(), draft);
        return draft;
    }

    public synchronized Draft updateDraft(Actor actor, String draftId, Definition definition, String justification, long expectedRevision) {
        Draft current = requiredDraft(draftId);
        require(actor, Permission.DRAFT);
        assertOwner(actor, current.authorId());
        assertScope(actor, definition);
        if (current.withdrawn()) throw new IllegalStateException("DRAFT_WITHDRAWN");
        if (current.revision() != expectedRevision) throw new IllegalStateException("DRAFT_REVISION_CONFLICT");
        Draft updated = new Draft(current.id(), definition, justification, current.parentVersionId(), current.revision() + 1,
                current.authorId(), current.createdAt(), clock.instant(), false);
        drafts.put(updated.id(), updated);
        return updated;
    }

    public synchronized Draft withdrawDraft(Actor actor, String draftId) {
        Draft current = requiredDraft(draftId);
        require(actor, Permission.DRAFT);
        assertOwner(actor, current.authorId());
        Draft withdrawn = new Draft(current.id(), current.definition(), current.justification(), current.parentVersionId(),
                current.revision() + 1, current.authorId(), current.createdAt(), clock.instant(), true);
        drafts.put(withdrawn.id(), withdrawn);
        return withdrawn;
    }

    public synchronized PolicyVersion validateAndSubmit(Actor actor, String draftId) {
        Draft draft = requiredDraft(draftId);
        require(actor, Permission.DRAFT);
        assertOwner(actor, draft.authorId());
        if (draft.withdrawn()) throw new IllegalStateException("DRAFT_WITHDRAWN");
        Validation structural = validator.validate(draft.definition());
        String digest = PolicyCanonicalizer.digest(draft.definition());
        PolicyGovernanceModels.Validation evidence = new PolicyGovernanceModels.Validation(structural.valid(), digest, structural.errors(), clock.instant());
        if (!evidence.valid()) throw new IllegalStateException("POLICY_VALIDATION_FAILED");
        long number = nextVersionNumber(draft.definition().policyId());
        ChangeRisk risk = classify(draft.definition(), draft.parentVersionId());
        PolicyVersion version = new PolicyVersion(UUID.randomUUID().toString(), draft.definition().policyId(), number,
                draft.parentVersionId(), draft.definition(), digest, risk, evidence, VersionState.IN_REVIEW, draft.authorId(), clock.instant());
        versions.put(version.id(), version);
        return version;
    }

    public synchronized Approval approve(Actor actor, String versionId, String expectedDigest, Duration validity) {
        require(actor, Permission.APPROVE);
        PolicyVersion version = requiredVersion(versionId);
        assertScope(actor, version.definition());
        if (version.state() != VersionState.IN_REVIEW || !version.validation().valid()) throw new IllegalStateException("VERSION_NOT_APPROVABLE");
        if (!version.digest().equals(expectedDigest)) throw new IllegalStateException("APPROVAL_DIGEST_MISMATCH");
        if (actor.id().equals(version.authorId())) throw new IllegalStateException("SELF_APPROVAL_FORBIDDEN");
        List<Approval> history = approvals.computeIfAbsent(versionId, unused -> new ArrayList<>());
        if (history.stream().anyMatch(approval -> approval.approverId().equals(actor.id()))) throw new IllegalStateException("DUPLICATE_APPROVER");
        Instant now = clock.instant();
        Approval approval = new Approval(versionId, expectedDigest, actor.id(), now, now.plus(validity == null ? Duration.ofHours(24) : validity), false);
        history.add(approval);
        versions.put(versionId, copy(version, VersionState.APPROVED));
        return approval;
    }

    public synchronized Release publish(Actor actor, Long tenantId, List<String> versionIds) {
        require(actor, Permission.PUBLISH);
        if (versionIds == null || versionIds.isEmpty()) throw new IllegalArgumentException("RELEASE_VERSIONS_REQUIRED");
        List<PolicyVersion> selected = versionIds.stream().map(this::requiredVersion).toList();
        selected.forEach(version -> assertScope(actor, version.definition()));
        if (!actor.platformAdministrator() && !java.util.Objects.equals(actor.tenantId(), tenantId)) throw new SecurityException("TENANT_SCOPE_DENIED");
        selected.forEach(this::assertPublishable);
        long sequence = ++releaseSequence;
        Release release = new Release(UUID.randomUUID().toString(), sequence, tenantId, versionIds,
                PolicyCanonicalizer.manifestDigest(selected), ReleaseState.PUBLISHED, actor.id(), clock.instant(), null);
        releases.put(release.id(), release);
        return release;
    }

    public synchronized Release activate(Actor actor, Release release) {
        require(actor, Permission.ACTIVATE);
        release = release == null ? null : releases.get(release.id());
        if (release == null || release.state() != ReleaseState.PUBLISHED) throw new IllegalStateException("RELEASE_NOT_ACTIVATABLE");
        if (!actor.platformAdministrator() && !java.util.Objects.equals(actor.tenantId(), release.tenantId())) throw new SecurityException("TENANT_SCOPE_DENIED");
        release.versionIds().stream().map(this::requiredVersion).forEach(this::assertPublishable);
        activeReleases.put(release.tenantId(), new Release(release.id(), release.sequence(), release.tenantId(), release.versionIds(),
                release.manifestDigest(), ReleaseState.ACTIVE, release.createdBy(), release.createdAt(), release.rollbackSourceId()));
        return activeReleases.get(release.tenantId());
    }

    public synchronized Release activeRelease(Long tenantId) {
        return activeReleases.get(tenantId);
    }

    private void assertPublishable(PolicyVersion version) {
        if (version.state() != VersionState.APPROVED || !version.validation().valid()) throw new IllegalStateException("VERSION_NOT_APPROVED");
        boolean current = approvals.getOrDefault(version.id(), List.of()).stream()
                .anyMatch(approval -> !approval.invalidated() && approval.digest().equals(version.digest()) && approval.expiresAt().isAfter(clock.instant()));
        if (!current) throw new IllegalStateException("CURRENT_INDEPENDENT_APPROVAL_REQUIRED");
    }

    private ChangeRisk classify(Definition definition, String parentId) {
        if (definition.effect() == Effect.DENY || definition.effect() == Effect.RESTRICT) return ChangeRisk.PROTECTED;
        if (parentId == null) return ChangeRisk.UNKNOWN;
        PolicyVersion parent = requiredVersion(parentId);
        if (parent.definition().effect() != definition.effect() || !parent.definition().targets().equals(definition.targets())) return ChangeRisk.EXPANDING;
        return ChangeRisk.METADATA_ONLY;
    }

    private long nextVersionNumber(String policyId) {
        return versions.values().stream().filter(version -> version.policyId().equals(policyId)).map(PolicyVersion::number)
                .max(Comparator.naturalOrder()).orElse(0L) + 1;
    }

    private PolicyVersion copy(PolicyVersion version, VersionState state) {
        return new PolicyVersion(version.id(), version.policyId(), version.number(), version.parentVersionId(), version.definition(), version.digest(),
                version.changeRisk(), version.validation(), state, version.authorId(), version.createdAt());
    }

    private Draft requiredDraft(String id) { return java.util.Objects.requireNonNull(drafts.get(id), "DRAFT_NOT_FOUND"); }
    private PolicyVersion requiredVersion(String id) { return java.util.Objects.requireNonNull(versions.get(id), "VERSION_NOT_FOUND"); }
    private void require(Actor actor, Permission permission) { if (actor == null || !actor.permissions().contains(permission)) throw new SecurityException("GOVERNANCE_PERMISSION_DENIED"); }
    private void assertOwner(Actor actor, String owner) { if (!actor.platformAdministrator() && !actor.id().equals(owner)) throw new SecurityException("DRAFT_OWNER_REQUIRED"); }
    private void assertScope(Actor actor, Definition definition) {
        if (definition == null) throw new IllegalArgumentException("POLICY_REQUIRED");
        if (definition.scope() == Scope.PLATFORM && !actor.platformAdministrator()) throw new SecurityException("PLATFORM_SCOPE_DENIED");
        if (definition.scope() == Scope.COMPANY && !java.util.Objects.equals(actor.tenantId(), definition.tenantId())) throw new SecurityException("TENANT_SCOPE_DENIED");
    }
}

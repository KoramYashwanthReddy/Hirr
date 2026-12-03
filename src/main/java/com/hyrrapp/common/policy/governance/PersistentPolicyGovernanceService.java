package com.hyrrapp.common.policy.governance;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.PolicyDefinitionValidator;
import com.hyrrapp.common.policy.PolicyEvaluationEngine;
import com.hyrrapp.common.policy.PolicyRegistryModels.Definition;
import com.hyrrapp.common.policy.PolicyRegistryModels.Effect;
import com.hyrrapp.common.policy.PolicyRegistryModels.Lifecycle;
import com.hyrrapp.common.policy.PolicyRegistryModels.Scope;
import com.hyrrapp.common.policy.PolicyRegistryModels.Validation;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.Actor;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.Approval;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.ChangeRisk;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.Draft;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.Permission;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.PolicyVersion;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.Release;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.ReleaseState;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.VersionState;
import com.hyrrapp.common.policy.governance.entity.PolicyGovernanceApprovalEntity;
import com.hyrrapp.common.policy.governance.entity.PolicyGovernanceDraftEntity;
import com.hyrrapp.common.policy.governance.entity.PolicyGovernanceReleaseEntity;
import com.hyrrapp.common.policy.governance.entity.PolicyGovernanceVersionEntity;
import com.hyrrapp.common.policy.governance.repository.PolicyGovernanceApprovalRepository;
import com.hyrrapp.common.policy.governance.repository.PolicyGovernanceDraftRepository;
import com.hyrrapp.common.policy.governance.repository.PolicyGovernanceReleaseRepository;
import com.hyrrapp.common.policy.governance.repository.PolicyGovernanceVersionRepository;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistent Spring-managed PAP bridge for Module 38 policy governance tables
 * (iam_policy_governance_*) with transactional outbox integration.
 */
@Service
@RequiredArgsConstructor
public class PersistentPolicyGovernanceService {

    public record VerifiedReleaseSnapshot(
            String releaseId,
            Long tenantId,
            long sequenceNumber,
            String manifestDigest,
            String evaluatorVersion,
            ReleaseState state,
            List<Definition> definitions,
            Instant verifiedAt
    ) {
        public VerifiedReleaseSnapshot {
            definitions = definitions == null ? List.of() : List.copyOf(definitions);
        }
    }

    private final PolicyGovernanceDraftRepository drafts;
    private final PolicyGovernanceVersionRepository versions;
    private final PolicyGovernanceApprovalRepository approvals;
    private final PolicyGovernanceReleaseRepository releases;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ObjectMapper objectMapper;
    private final PolicyDefinitionValidator validator = new PolicyDefinitionValidator();

    @Transactional
    public Draft createDraft(Actor actor, Definition definition, String justification, String parentVersionId) {
        requirePermission(actor, Permission.DRAFT);
        assertScope(actor, definition);
        if (justification == null || justification.isBlank()) {
            throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR, "Policy draft justification is required");
        }
        Instant now = Instant.now();
        String id = UUID.randomUUID().toString();
        PolicyGovernanceDraftEntity entity = PolicyGovernanceDraftEntity.builder()
                .id(id)
                .policyId(definition.policyId())
                .companyId(definition.tenantId())
                .definitionSnapshot(toJson(definition))
                .justification(justification.trim())
                .parentVersionId(parentVersionId)
                .revision(0L)
                .authorId(parseActorId(actor.id()))
                .withdrawn(false)
                .createdAt(now)
                .updatedAt(now)
                .build();
        drafts.save(entity);
        return new Draft(id, definition, entity.getJustification(), parentVersionId, 0L, actor.id(), now, now, false);
    }

    @Transactional
    public PolicyVersion validateAndSubmit(Actor actor, String draftId) {
        requirePermission(actor, Permission.DRAFT);
        PolicyGovernanceDraftEntity draft = drafts.findById(draftId)
                .orElseThrow(() -> PolicyEnforcementException.badRequest(ErrorCode.RESOURCE_NOT_FOUND, "Draft not found"));
        if (draft.isWithdrawn()) {
            throw PolicyEnforcementException.conflict(ErrorCode.CONFLICT, "Withdrawn draft cannot be submitted");
        }
        Definition def = fromJson(draft.getDefinitionSnapshot(), Definition.class);
        assertScope(actor, def);
        Definition validatedDef = new Definition(def.policyId(), def.namespace(), def.code(), def.scope(), def.tenantId(),
                def.classification(), def.effect(), def.targets(), def.conditions(), def.obligations(),
                Lifecycle.VALIDATED, def.revision());
        Validation structural = validator.validate(validatedDef);
        String digest = PolicyCanonicalizer.digest(validatedDef);
        PolicyGovernanceModels.Validation evidence = new PolicyGovernanceModels.Validation(
                structural.valid(), digest, structural.errors(), Instant.now());
        if (!evidence.valid()) {
            throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR, "Policy structural validation failed");
        }
        long nextNumber = versions.findTopByPolicyIdOrderByVersionNumberDesc(validatedDef.policyId())
                .map(v -> v.getVersionNumber() + 1).orElse(1L);
        ChangeRisk risk = classifyRisk(validatedDef, draft.getParentVersionId());
        String versionId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        PolicyGovernanceVersionEntity entity = PolicyGovernanceVersionEntity.builder()
                .id(versionId)
                .policyId(validatedDef.policyId())
                .companyId(validatedDef.tenantId())
                .versionNumber(nextNumber)
                .parentVersionId(draft.getParentVersionId())
                .definitionDigest(digest)
                .definitionSnapshot(toJson(validatedDef))
                .validationEvidence(toJson(evidence))
                .changeRisk(risk.name())
                .state(VersionState.IN_REVIEW.name())
                .authorId(draft.getAuthorId())
                .createdAt(now)
                .build();
        versions.save(entity);
        return toVersionModel(entity, validatedDef, evidence);
    }

    @Transactional
    public Approval approve(Actor actor, String versionId, String expectedDigest, Duration validity) {
        requirePermission(actor, Permission.APPROVE);
        PolicyGovernanceVersionEntity entity = versions.findById(versionId)
                .orElseThrow(() -> PolicyEnforcementException.badRequest(ErrorCode.RESOURCE_NOT_FOUND, "Policy version not found"));
        Definition def = fromJson(entity.getDefinitionSnapshot(), Definition.class);
        assertScope(actor, def);
        if (!VersionState.IN_REVIEW.name().equals(entity.getState())) {
            throw PolicyEnforcementException.conflict(ErrorCode.CONFLICT, "Policy version is not in review");
        }
        if (!Objects.equals(entity.getDefinitionDigest(), expectedDigest)) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_SNAPSHOT_INVALID, "Approval digest mismatch");
        }
        Long actorNumId = parseActorId(actor.id());
        if (Objects.equals(actorNumId, entity.getAuthorId())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED, "Self-approval of policy version is forbidden");
        }
        if (approvals.existsByVersionIdAndApproverId(versionId, actorNumId)) {
            throw PolicyEnforcementException.conflict(ErrorCode.CONFLICT, "Duplicate approver is not permitted");
        }
        Instant now = Instant.now();
        Instant expiresAt = now.plus(validity == null ? Duration.ofHours(24) : validity);
        PolicyGovernanceApprovalEntity approval = PolicyGovernanceApprovalEntity.builder()
                .versionId(versionId)
                .definitionDigest(expectedDigest)
                .approverId(actorNumId)
                .approvedAt(now)
                .expiresAt(expiresAt)
                .invalidated(false)
                .build();
        approvals.save(approval);
        entity.setState(VersionState.APPROVED.name());
        versions.save(entity);
        return new Approval(versionId, expectedDigest, actor.id(), now, expiresAt, false);
    }

    @Transactional
    public Release publish(Actor actor, Long tenantId, List<String> versionIds) {
        requirePermission(actor, Permission.PUBLISH);
        if (versionIds == null || versionIds.isEmpty()) {
            throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR, "At least one version ID is required");
        }
        if (!actor.platformAdministrator() && !Objects.equals(actor.tenantId(), tenantId)) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED, "Tenant scope denied for publish");
        }
        List<PolicyVersion> selected = versionIds.stream().map(this::requireApprovableVersion).toList();
        for (PolicyVersion v : selected) {
            assertScope(actor, v.definition());
        }
        long seq = releases.findTopByOrderBySequenceNumberDesc().map(r -> r.getSequenceNumber() + 1).orElse(1L);
        String manifestDigest = PolicyCanonicalizer.manifestDigest(selected);
        String releaseId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Map<String, Object> manifestPayload = Map.of(
                "versionIds", versionIds,
                "evaluatorVersion", PolicyEvaluationEngine.EVALUATOR_VERSION,
                "manifestDigest", manifestDigest,
                "tenantId", tenantId == null ? "PLATFORM" : tenantId
        );
        PolicyGovernanceReleaseEntity entity = PolicyGovernanceReleaseEntity.builder()
                .id(releaseId)
                .companyId(tenantId)
                .sequenceNumber(seq)
                .manifestDigest(manifestDigest)
                .manifest(toJson(manifestPayload))
                .state(ReleaseState.PUBLISHED.name())
                .createdBy(parseActorId(actor.id()))
                .createdAt(now)
                .build();
        releases.save(entity);
        return toReleaseModel(entity, versionIds);
    }

    @Transactional
    public Release activate(Actor actor, String releaseId) {
        requirePermission(actor, Permission.ACTIVATE);
        PolicyGovernanceReleaseEntity entity = releases.findById(releaseId)
                .orElseThrow(() -> PolicyEnforcementException.badRequest(ErrorCode.RESOURCE_NOT_FOUND, "Policy release not found"));
        if (!ReleaseState.PUBLISHED.name().equals(entity.getState())) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_RELEASE_INCOMPATIBLE, "Release must be PUBLISHED to activate");
        }
        if (!actor.platformAdministrator() && !Objects.equals(actor.tenantId(), entity.getCompanyId())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED, "Tenant scope denied for activation");
        }
        List<String> versionIds = extractVersionIds(entity.getManifest());
        List<PolicyVersion> selected = versionIds.stream().map(this::requireApprovableVersion).toList();
        String expectedManifestDigest = PolicyCanonicalizer.manifestDigest(selected);
        if (!Objects.equals(expectedManifestDigest, entity.getManifestDigest())) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_SNAPSHOT_INVALID, "Release manifest digest mismatch");
        }

        Optional<PolicyGovernanceReleaseEntity> currentActive = releases.findByCompanyIdAndState(
                entity.getCompanyId(), ReleaseState.ACTIVE.name());
        currentActive.ifPresent(prev -> {
            if (prev.getSequenceNumber() >= entity.getSequenceNumber()) {
                throw PolicyEnforcementException.conflict(ErrorCode.POLICY_REVISION_STALE,
                        "Cannot activate superseded or older policy release sequence");
            }
            prev.setState(ReleaseState.SUPERSEDED.name());
            releases.save(prev);
            emitOutbox("POLICY_RELEASE_SUPERSEDED", prev.getId(), prev.getCompanyId(), prev.getSequenceNumber(), prev.getManifestDigest());
        });

        entity.setState(ReleaseState.ACTIVE.name());
        PolicyGovernanceReleaseEntity saved = releases.save(entity);
        emitOutbox("POLICY_RELEASE_ACTIVATED", saved.getId(), saved.getCompanyId(), saved.getSequenceNumber(), saved.getManifestDigest());
        return toReleaseModel(saved, versionIds);
    }

    @Transactional
    public Release suspend(Actor actor, String releaseId, String reason) {
        requirePermission(actor, Permission.SUSPEND);
        PolicyGovernanceReleaseEntity entity = releases.findById(releaseId)
                .orElseThrow(() -> PolicyEnforcementException.badRequest(ErrorCode.RESOURCE_NOT_FOUND, "Policy release not found"));
        if (!actor.platformAdministrator() && !Objects.equals(actor.tenantId(), entity.getCompanyId())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED, "Tenant scope denied for suspension");
        }
        entity.setState(ReleaseState.SUSPENDED.name());
        PolicyGovernanceReleaseEntity saved = releases.save(entity);
        emitOutbox("POLICY_RELEASE_SUSPENDED", saved.getId(), saved.getCompanyId(), saved.getSequenceNumber(), saved.getManifestDigest());
        return toReleaseModel(saved, extractVersionIds(saved.getManifest()));
    }

    @Transactional(readOnly = true)
    public Optional<VerifiedReleaseSnapshot> resolveActiveSnapshot(Long tenantId) {
        Optional<PolicyGovernanceReleaseEntity> releaseOpt = releases.findByCompanyIdAndState(tenantId, ReleaseState.ACTIVE.name());
        if (releaseOpt.isEmpty() && tenantId != null) {
            releaseOpt = releases.findByCompanyIdAndState(null, ReleaseState.ACTIVE.name());
        }
        if (releaseOpt.isEmpty()) {
            return Optional.empty();
        }
        PolicyGovernanceReleaseEntity release = releaseOpt.get();
        List<String> versionIds = extractVersionIds(release.getManifest());
        List<PolicyVersion> loaded = versionIds.stream().map(this::requireApprovableVersion).toList();
        String recomputedDigest = PolicyCanonicalizer.manifestDigest(loaded);
        if (!Objects.equals(recomputedDigest, release.getManifestDigest())) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_SNAPSHOT_INVALID,
                    "Active policy release snapshot digest verification failed");
        }
        List<Definition> definitions = loaded.stream().map(PolicyVersion::definition).toList();
        return Optional.of(new VerifiedReleaseSnapshot(
                release.getId(),
                release.getCompanyId(),
                release.getSequenceNumber(),
                release.getManifestDigest(),
                PolicyEvaluationEngine.EVALUATOR_VERSION,
                ReleaseState.ACTIVE,
                definitions,
                Instant.now()));
    }

    private PolicyVersion requireApprovableVersion(String versionId) {
        PolicyGovernanceVersionEntity entity = versions.findById(versionId)
                .orElseThrow(() -> PolicyEnforcementException.conflict(ErrorCode.POLICY_SNAPSHOT_INVALID, "Referenced version missing"));
        if (!VersionState.APPROVED.name().equals(entity.getState())) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_RELEASE_INCOMPATIBLE, "Version is not APPROVED");
        }
        Definition def = fromJson(entity.getDefinitionSnapshot(), Definition.class);
        String actualDigest = PolicyCanonicalizer.digest(def);
        if (!Objects.equals(actualDigest, entity.getDefinitionDigest())) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_SNAPSHOT_INVALID, "Version definition digest tampered");
        }
        boolean hasValidApproval = approvals.findByVersionIdOrderByExpiresAtDescIdDesc(versionId).stream()
                .anyMatch(a -> !a.isInvalidated()
                        && Objects.equals(a.getDefinitionDigest(), entity.getDefinitionDigest())
                        && a.getExpiresAt().isAfter(Instant.now()));
        if (!hasValidApproval) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_RELEASE_INCOMPATIBLE, "No unexpired independent approval found");
        }
        PolicyGovernanceModels.Validation val = fromJson(entity.getValidationEvidence(), PolicyGovernanceModels.Validation.class);
        return toVersionModel(entity, def, val);
    }

    private ChangeRisk classifyRisk(Definition definition, String parentId) {
        if (definition.effect() == Effect.DENY || definition.effect() == Effect.RESTRICT) return ChangeRisk.PROTECTED;
        if (parentId == null) return ChangeRisk.UNKNOWN;
        return versions.findById(parentId).map(parent -> {
            Definition pDef = fromJson(parent.getDefinitionSnapshot(), Definition.class);
            if (pDef.effect() != definition.effect() || !Objects.equals(pDef.targets(), definition.targets())) {
                return ChangeRisk.EXPANDING;
            }
            return ChangeRisk.METADATA_ONLY;
        }).orElse(ChangeRisk.UNKNOWN);
    }

    private void emitOutbox(String eventType, String releaseId, Long tenantId, long sequence, String digest) {
        String payload = toJson(Map.of(
                "releaseId", releaseId,
                "tenantId", tenantId == null ? "PLATFORM" : tenantId,
                "sequence", sequence,
                "manifestDigest", digest,
                "occurredAt", Instant.now().toString()
        ));
        outboxEvents.save(ProcessingOutboxEventEntity.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .aggregateType("POLICY_RELEASE")
                .aggregateId(releaseId)
                .payloadJson(payload)
                .status("PENDING")
                .createdAt(Instant.now())
                .build());
    }

    private PolicyVersion toVersionModel(PolicyGovernanceVersionEntity entity, Definition def, PolicyGovernanceModels.Validation val) {
        return new PolicyVersion(entity.getId(), entity.getPolicyId(), entity.getVersionNumber(), entity.getParentVersionId(),
                def, entity.getDefinitionDigest(), ChangeRisk.valueOf(entity.getChangeRisk()), val,
                VersionState.valueOf(entity.getState()), entity.getAuthorId() == null ? "0" : String.valueOf(entity.getAuthorId()),
                entity.getCreatedAt());
    }

    private Release toReleaseModel(PolicyGovernanceReleaseEntity entity, List<String> versionIds) {
        return new Release(entity.getId(), entity.getSequenceNumber(), entity.getCompanyId(), versionIds,
                entity.getManifestDigest(), ReleaseState.valueOf(entity.getState()),
                entity.getCreatedBy() == null ? "0" : String.valueOf(entity.getCreatedBy()),
                entity.getCreatedAt(), entity.getRollbackSourceId());
    }

    private List<String> extractVersionIds(String manifestJson) {
        Map<String, Object> parsed = fromJson(manifestJson, new TypeReference<>() {});
        Object raw = parsed.get("versionIds");
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    private void requirePermission(Actor actor, Permission permission) {
        if (actor == null || !actor.permissions().contains(permission)) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED, "Governance permission denied: " + permission);
        }
    }

    private void assertScope(Actor actor, Definition definition) {
        if (definition == null) throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR, "Policy definition required");
        if (definition.scope() == Scope.PLATFORM && !actor.platformAdministrator()) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED, "Platform policy scope denied");
        }
        if (definition.scope() == Scope.COMPANY && !actor.platformAdministrator()
                && !Objects.equals(actor.tenantId(), definition.tenantId())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED, "Tenant policy scope denied");
        }
    }

    private Long parseActorId(String actorId) {
        try {
            return Long.parseLong(actorId);
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize policy governance payload", ex);
        }
    }

    private <T> T fromJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException ex) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_SNAPSHOT_INVALID, "Invalid stored policy JSON");
        }
    }

    private <T> T fromJson(String json, TypeReference<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException ex) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_SNAPSHOT_INVALID, "Invalid stored policy manifest JSON");
        }
    }
}

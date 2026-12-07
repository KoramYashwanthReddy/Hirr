package com.hyrrapp.common.policy.enforcement.mode;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.distribution.PolicyDistributionService;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementModeConfigEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementModeHistoryEntity;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.AdapterLifecycleState;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.CompatibilityStatus;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.RevisionType;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService.ParityCoverageReport;
import com.hyrrapp.common.policy.enforcement.parity.EnforcementDiscrepancyService;
import com.hyrrapp.common.policy.enforcement.repository.EnforcementModeConfigRepository;
import com.hyrrapp.common.policy.enforcement.repository.EnforcementModeHistoryRepository;
import com.hyrrapp.common.policy.enforcement.revision.SecurityRevisionService;
import com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService.VerifiedReleaseSnapshot;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Enforcement Mode Governance Service (Part J).
 * Prevents unauthorized shadow-to-authoritative promotion, preserves optimistic concurrency,
 * supports emergency restriction, and enforces rollback safety without restoring revoked access.
 */
@Service
@RequiredArgsConstructor
public class EnforcementModeGovernanceService {

    private static final Set<String> AUTHORITATIVE_ELIGIBLE_STATES = Set.of(
            AdapterLifecycleState.PARITY_VERIFIED.name(),
            AdapterLifecycleState.PILOT_ELIGIBLE.name(),
            AdapterLifecycleState.ACTIVE.name()
    );

    private final EnforcementModeConfigRepository modeConfigRepository;
    private final EnforcementModeHistoryRepository historyRepository;
    private final DomainAdapterRegistryService adapterRegistry;
    private final PolicyDistributionService distributionService;
    private final DecisionParityService parityService;
    private final EnforcementDiscrepancyService discrepancyService;
    private final SecurityRevisionService revisionService;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ObjectMapper objectMapper;

    public record TransitionPreview(
            String scopeKey,
            EnforcementMode currentMode,
            EnforcementMode proposedMode,
            boolean permitted,
            List<String> blockers,
            ParityCoverageReport parityCoverage,
            long unresolvedSecurityBlockers,
            String activeReleaseId
    ) { }

    @Transactional(readOnly = true)
    public EnforcementMode resolveEffectiveMode(String domainId, String serviceName, String operationName, String resourceType, Long companyId) {
        // A broad emergency restriction must dominate a narrower tenant override.
        // For ordinary modes, the most specific tenant configuration wins.
        List<String> keys = new ArrayList<>();
        for (Long tenant : companyId == null ? java.util.Collections.<Long>singletonList(null)
                : java.util.Arrays.asList(companyId, null)) {
            for (String service : scopeCandidates(serviceName)) {
                for (String operation : scopeCandidates(operationName)) {
                    for (String resource : scopeCandidates(resourceType)) {
                        keys.add(buildScopeKey(domainId, service, operation, resource, tenant));
                    }
                }
            }
        }
        Map<String, EnforcementMode> configured = new java.util.HashMap<>();
        for (EnforcementModeConfigEntity config : modeConfigRepository.findByScopeKeyIn(keys)) {
            configured.put(config.getScopeKey(), EnforcementMode.valueOf(config.getCurrentMode()));
        }
        if (configured.containsValue(EnforcementMode.RESTRICTED)) return EnforcementMode.RESTRICTED;
        for (String key : keys) {
            EnforcementMode mode = configured.get(key);
            if (mode != null) return mode;
        }
        return EnforcementMode.LEGACY_ONLY;
    }

    private List<String> scopeCandidates(String value) {
        return value == null || value.isBlank() || "*".equals(value)
                ? List.of("*") : List.of(value, "*");
    }

    @Transactional(readOnly = true)
    public List<EnforcementModeConfigEntity> listConfigs(String domainId) {
        return (domainId == null || domainId.isBlank())
                ? modeConfigRepository.findAllByOrderByDomainIdAscScopeKeyAsc()
                : modeConfigRepository.findByDomainIdOrderByUpdatedAtDesc(domainId);
    }

    @Transactional(readOnly = true)
    public List<EnforcementModeHistoryEntity> history(String configId) {
        return (configId == null || configId.isBlank())
                ? historyRepository.findTop50ByOrderByCreatedAtDescIdDesc()
                : historyRepository.findByConfigIdOrderByCreatedAtDescIdDesc(configId);
    }

    @Transactional(readOnly = true)
    public TransitionPreview previewTransition(
            String domainId,
            String serviceName,
            String operationName,
            String resourceType,
            Long companyId,
            EnforcementMode proposedMode,
            String pilotCohort) {
        String scopeKey = buildScopeKey(domainId, serviceName, operationName, resourceType, companyId);
        EnforcementMode currentMode = resolveEffectiveMode(domainId, serviceName, operationName, resourceType, companyId);
        List<String> blockers = new ArrayList<>();

        Optional<DomainAdapterEntity> adapterOpt = adapterRegistry.findByDomain(domainId);
        if (adapterOpt.isEmpty()) {
            blockers.add("DOMAIN_ADAPTER_UNAVAILABLE");
        } else {
            DomainAdapterEntity adapter = adapterOpt.get();
            if (!CompatibilityStatus.COMPATIBLE.name().equals(adapter.getCompatibilityStatus())) {
                blockers.add("DOMAIN_ADAPTER_INCOMPATIBLE");
            }
            if ((proposedMode == EnforcementMode.CANONICAL_PILOT || proposedMode == EnforcementMode.CANONICAL_ENFORCED)
                    && !AUTHORITATIVE_ELIGIBLE_STATES.contains(adapter.getLifecycleState())) {
                blockers.add("DOMAIN_ADAPTER_NOT_VERIFIED:" + adapter.getLifecycleState());
            }
        }

        long securityBlockers = companyId == null
                ? discrepancyService.countUnresolvedSecurityBlockers(domainId)
                : discrepancyService.countUnresolvedSecurityBlockers(domainId, companyId);
        ParityCoverageReport coverage = companyId == null
                ? parityService.computeCoverage(domainId)
                : parityService.computeCoverage(domainId, companyId);
        String releaseId = null;

        if (proposedMode == EnforcementMode.CANONICAL_PILOT || proposedMode == EnforcementMode.CANONICAL_ENFORCED
                || proposedMode == EnforcementMode.DUAL_RESTRICTIVE) {
            try {
                VerifiedReleaseSnapshot snap = distributionService.requireVerifiedSnapshotForEnforcement(companyId);
                releaseId = snap.releaseId();
            } catch (RuntimeException ex) {
                blockers.add("POLICY_RELEASE_UNAVAILABLE_OR_INCOMPATIBLE");
            }
        }

        if (proposedMode == EnforcementMode.CANONICAL_PILOT || proposedMode == EnforcementMode.CANONICAL_ENFORCED) {
            if (securityBlockers > 0) {
                blockers.add("UNRESOLVED_SECURITY_DISCREPANCIES:" + securityBlockers);
            }
            if (coverage.totalComparisons() < 1 || coverage.comparabilityPct() < 80.0
                    || coverage.incompleteComparisons() > 0 || coverage.unsupportedComparisons() > 0) {
                blockers.add("ENFORCEMENT_PARITY_INCOMPLETE");
            }
            if (proposedMode == EnforcementMode.CANONICAL_PILOT && (pilotCohort == null || pilotCohort.isBlank())) {
                blockers.add("PILOT_SCOPE_NOT_AUTHORIZED:COHORT_REQUIRED");
            }
        }

        return new TransitionPreview(scopeKey, currentMode, proposedMode, blockers.isEmpty(),
                blockers, coverage, securityBlockers, releaseId);
    }

    @Transactional
    public EnforcementModeConfigEntity transitionMode(
            String domainId,
            String serviceName,
            String operationName,
            String resourceType,
            Long companyId,
            EnforcementMode proposedMode,
            String pilotCohort,
            String reason,
            Long expectedVersion,
            String actor) {
        if (reason == null || reason.isBlank()) {
            throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR, "Mode transition reason is required");
        }
        TransitionPreview preview = previewTransition(domainId, serviceName, operationName, resourceType, companyId, proposedMode, pilotCohort);
        if (!preview.permitted()) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ENFORCEMENT_SECURITY_GATE_FAILED,
                    "Mode transition blocked: " + String.join(", ", preview.blockers()));
        }
        DomainAdapterEntity adapter = adapterRegistry.findByDomain(domainId)
                .orElseThrow(() -> PolicyEnforcementException.badRequest(ErrorCode.DOMAIN_ADAPTER_UNAVAILABLE, "Adapter missing"));

        String scopeKey = preview.scopeKey();
        EnforcementModeConfigEntity entity = modeConfigRepository.findByScopeKey(scopeKey).orElse(null);
        if (entity != null && expectedVersion != null && !expectedVersion.equals(entity.getVersion())) {
            throw PolicyEnforcementException.conflict(ErrorCode.CONCURRENCY_CONFLICT,
                    "Enforcement mode configuration was modified concurrently");
        }

        EnforcementMode prevMode = entity == null ? EnforcementMode.LEGACY_ONLY : EnforcementMode.valueOf(entity.getCurrentMode());
        long rev = revisionService.incrementRevision(RevisionType.POLICY, companyId, null, actor);
        Instant now = Instant.now();

        if (entity == null) {
            entity = EnforcementModeConfigEntity.builder()
                    .id(UUID.randomUUID().toString())
                    .scopeKey(scopeKey)
                    .domainId(domainId)
                    .serviceName(serviceName)
                    .operationName(operationName)
                    .resourceType(resourceType)
                    .companyId(companyId)
                    .adapterId(adapter.getId())
                    .adapterVersion(adapter.getAdapterVersion())
                    .build();
        }
        entity.setCurrentMode(proposedMode.name());
        entity.setReleaseId(preview.activeReleaseId());
        entity.setPilotEligible(proposedMode == EnforcementMode.CANONICAL_PILOT || proposedMode == EnforcementMode.CANONICAL_ENFORCED);
        entity.setPilotCohort(pilotCohort);
        entity.setEmergencyRestricted(proposedMode == EnforcementMode.RESTRICTED);
        entity.setSecurityRevision(rev);
        entity.setUpdatedBy(actor == null ? "SYSTEM" : actor);
        entity.setUpdatedAt(now);
        EnforcementModeConfigEntity saved = modeConfigRepository.save(entity);

        String evidenceDigest = sha256(scopeKey + "|" + prevMode + "|" + proposedMode + "|" + rev);
        historyRepository.save(EnforcementModeHistoryEntity.builder()
                .configId(saved.getId())
                .domainId(domainId)
                .companyId(companyId)
                .previousMode(prevMode.name())
                .nextMode(proposedMode.name())
                .actor(actor == null ? "SYSTEM" : actor)
                .reason(reason.trim())
                .evidenceDigest(evidenceDigest)
                .resultingRevision(rev)
                .createdAt(now)
                .build());

        emitModeOutbox("ENFORCEMENT_MODE_CHANGED", saved, prevMode.name());
        return saved;
    }

    @Transactional
    public EnforcementModeConfigEntity emergencyRestrict(
            String domainId, String serviceName, String operationName, String resourceType, Long companyId, String reason, String actor) {
        if (reason == null || reason.isBlank()) {
            throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR, "Emergency restriction reason is required");
        }
        EnforcementModeConfigEntity saved = transitionMode(
                domainId, serviceName, operationName, resourceType, companyId,
                EnforcementMode.RESTRICTED, null, "EMERGENCY_RESTRICTION: " + reason, null, actor);
        emitModeOutbox("ENFORCEMENT_RESTRICTED", saved, saved.getCurrentMode());
        return saved;
    }

    @Transactional
    public EnforcementModeConfigEntity rollbackMode(
            String domainId, String serviceName, String operationName, String resourceType, Long companyId,
            EnforcementMode targetSafeMode, String reason, String actor) {
        if (targetSafeMode != EnforcementMode.LEGACY_ONLY
                && targetSafeMode != EnforcementMode.LEGACY_WITH_SHADOW
                && targetSafeMode != EnforcementMode.DUAL_RESTRICTIVE
                && targetSafeMode != EnforcementMode.RESTRICTED) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ENFORCEMENT_TRANSITION_FORBIDDEN,
                    "Rollback target must be a safe conservative mode");
        }
        return transitionMode(domainId, serviceName, operationName, resourceType, companyId,
                targetSafeMode, null, "ROLLBACK: " + reason, null, actor);
    }

    public String buildScopeKey(String domainId, String serviceName, String operationName, String resourceType, Long companyId) {
        return domainId + "|" + (serviceName == null ? "*" : serviceName) + "|" + (operationName == null ? "*" : operationName)
                + "|" + (resourceType == null ? "*" : resourceType) + "|t=" + (companyId == null ? "PLATFORM" : companyId);
    }

    private void emitModeOutbox(String eventType, EnforcementModeConfigEntity entity, String previousMode) {
        try {
            outboxEvents.save(ProcessingOutboxEventEntity.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(eventType)
                    .aggregateType("ENFORCEMENT_MODE")
                    .aggregateId(entity.getId())
                    .payloadJson(objectMapper.writeValueAsString(Map.of(
                            "configId", entity.getId(),
                            "domainId", entity.getDomainId(),
                            "previousMode", previousMode,
                            "currentMode", entity.getCurrentMode(),
                            "securityRevision", entity.getSecurityRevision())))
                    .status("PENDING")
                    .createdAt(Instant.now())
                    .build());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Mode outbox serialization error", ex);
        }
    }

    private String sha256(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}

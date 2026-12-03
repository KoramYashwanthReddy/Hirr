package com.hyrrapp.common.policy.enforcement.adapter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.PolicyEvaluationEngine;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementPointEntity;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.AdapterLifecycleState;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.CompatibilityStatus;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.RevisionType;
import com.hyrrapp.common.policy.enforcement.obligation.MandatoryObligationRegistry;
import com.hyrrapp.common.policy.enforcement.repository.DomainAdapterRepository;
import com.hyrrapp.common.policy.enforcement.repository.EnforcementPointRepository;
import com.hyrrapp.common.policy.enforcement.revision.SecurityRevisionService;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Canonical Domain Adapter Registry & Enforcement Point Inventory (Parts E & G).
 * Prevents arbitrary executable adapter registration, enforces compatibility checks,
 * tracks adapter lifecycle, and discovers missing enforcement points.
 */
@Service
@RequiredArgsConstructor
public class DomainAdapterRegistryService {

    private static final Set<String> APPROVED_CONTEXT_PROVIDERS = Set.of(
            "IDENTITY", "SESSION", "ROLE", "PERMISSION", "TENANT", "ORGANIZATION",
            "RESOURCE", "RELATIONSHIP", "ATTRIBUTE", "CONTEXTUAL", "FIELD", "ENTITLEMENT"
    );

    private final DomainAdapterRepository adapterRepository;
    private final EnforcementPointRepository enforcementPointRepository;
    private final BusinessDomainAdapterCatalog catalog;
    private final MandatoryObligationRegistry obligationRegistry;
    private final SecurityRevisionService revisionService;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ObjectMapper objectMapper;

    @PostConstruct
    @Transactional
    public void seedBuiltInCatalogIfMissing() {
        for (DomainAuthorizationAdapter adapter : catalog.builtInAdapters()) {
            if (adapterRepository.findById(adapter.adapterId()).isEmpty()) {
                DomainAdapterEntity entity = DomainAdapterEntity.builder()
                        .id(adapter.adapterId())
                        .domainId(adapter.domainId())
                        .owningModule(adapter.owningModule())
                        .owningService(adapter.owningService())
                        .adapterVersion(adapter.adapterVersion())
                        .supportedResourcesJson(toJson(adapter.supportedResourceTypes()))
                        .supportedActionsJson(toJson(adapter.supportedActions()))
                        .supportedPermissionsJson(toJson(adapter.supportedPermissions()))
                        .requiredContextJson(toJson(adapter.requiredContextProviders()))
                        .supportedObligationsJson(toJson(adapter.supportedObligations()))
                        .supportedModesJson(toJson(adapter.supportedModes().stream().map(Enum::name).toList()))
                        .compatibilityStatus(CompatibilityStatus.COMPATIBLE.name())
                        .compatibilityFindingsJson(toJson(List.of("EVALUATOR_" + PolicyEvaluationEngine.EVALUATOR_VERSION + "_COMPATIBLE")))
                        .lifecycleState(AdapterLifecycleState.SHADOW_READY.name())
                        .verificationStatus("IMPLEMENTED_SHADOW_READY")
                        .securityRevision(1L)
                        .registeredBy("SYSTEM_CATALOG")
                        .build();
                adapterRepository.save(entity);
            }
            for (DomainAuthorizationAdapter.EnforcementPointBlueprint bp : adapter.enforcementPoints()) {
                if (enforcementPointRepository.findById(bp.id()).isEmpty()) {
                    boolean obligationsSupported = obligationRegistry.supportsAll(
                            bp.requiredObligations(), adapter.supportedObligations());
                    enforcementPointRepository.save(EnforcementPointEntity.builder()
                            .id(bp.id())
                            .domainId(adapter.domainId())
                            .adapterId(adapter.adapterId())
                            .layer(bp.layer())
                            .location(bp.location())
                            .resourceType(bp.resourceType())
                            .actionName(bp.actionName())
                            .canonicalPermission(bp.canonicalPermission())
                            .requiredObligationsJson(toJson(bp.requiredObligations()))
                            .obligationCompatible(obligationsSupported)
                            .enforcedVerified(bp.enforcedVerified())
                            .missingEnforcement(bp.missingEnforcement())
                            .verificationEvidence(bp.verificationEvidence())
                            .build());
                }
            }
        }
    }

    @Transactional(readOnly = true)
    public List<DomainAdapterEntity> listAdapters() {
        return adapterRepository.findAllByOrderByDomainIdAsc();
    }

    @Transactional(readOnly = true)
    public DomainAdapterEntity getAdapter(String adapterId) {
        return adapterRepository.findById(adapterId)
                .orElseThrow(() -> PolicyEnforcementException.badRequest(
                        ErrorCode.DOMAIN_ADAPTER_UNAVAILABLE, "Domain adapter not found: " + adapterId));
    }

    @Transactional(readOnly = true)
    public Optional<DomainAdapterEntity> findByDomain(String domainId) {
        return adapterRepository.findByDomainIdOrderByUpdatedAtDesc(domainId).stream().findFirst();
    }

    @Transactional(readOnly = true)
    public List<EnforcementPointEntity> listEnforcementPoints(String domainId) {
        return domainId == null || domainId.isBlank()
                ? enforcementPointRepository.findAllByOrderByDomainIdAscIdAsc()
                : enforcementPointRepository.findByDomainIdOrderByIdAsc(domainId);
    }

    @Transactional(readOnly = true)
    public List<EnforcementPointEntity> listMissingEnforcementFindings() {
        return enforcementPointRepository.findByMissingEnforcementTrueOrderByDomainIdAsc();
    }

    @Transactional
    public DomainAdapterEntity registerApprovedAdapterConfiguration(
            String adapterId,
            String domainId,
            String owningModule,
            String owningService,
            String adapterVersion,
            Set<String> resources,
            Set<String> actions,
            Set<String> permissions,
            Set<String> requiredContext,
            Set<String> supportedObligations,
            Set<EnforcementMode> supportedModes,
            String actor) {
        if (adapterId == null || adapterId.isBlank() || domainId == null || domainId.isBlank()
                || owningModule == null || owningModule.isBlank() || owningService == null || owningService.isBlank()
                || adapterVersion == null || adapterVersion.isBlank()) {
            throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR, "Adapter metadata is incomplete");
        }
        // Only declarative configuration for approved built-in or reviewed domains is permitted;
        // never accept executable code or unknown context providers.
        if (requiredContext != null && !APPROVED_CONTEXT_PROVIDERS.containsAll(requiredContext)) {
            throw PolicyEnforcementException.badRequest(ErrorCode.DOMAIN_ADAPTER_INCOMPATIBLE,
                    "Unsupported context provider requested");
        }
        if (adapterRepository.findByDomainIdAndAdapterVersion(domainId, adapterVersion).isPresent()) {
            throw PolicyEnforcementException.conflict(ErrorCode.DUPLICATE_RESOURCE,
                    "Adapter version already registered for domain " + domainId);
        }

        List<String> findings = evaluateCompatibilityFindings(requiredContext, supportedObligations);
        CompatibilityStatus compat = findings.isEmpty() ? CompatibilityStatus.COMPATIBLE : CompatibilityStatus.INCOMPATIBLE;
        AdapterLifecycleState initialState = compat == CompatibilityStatus.COMPATIBLE
                ? AdapterLifecycleState.REGISTERED : AdapterLifecycleState.INCOMPATIBLE;

        DomainAdapterEntity entity = DomainAdapterEntity.builder()
                .id(adapterId)
                .domainId(domainId)
                .owningModule(owningModule)
                .owningService(owningService)
                .adapterVersion(adapterVersion)
                .supportedResourcesJson(toJson(resources == null ? Set.of() : resources))
                .supportedActionsJson(toJson(actions == null ? Set.of() : actions))
                .supportedPermissionsJson(toJson(permissions == null ? Set.of() : permissions))
                .requiredContextJson(toJson(requiredContext == null ? Set.of() : requiredContext))
                .supportedObligationsJson(toJson(supportedObligations == null ? Set.of() : supportedObligations))
                .supportedModesJson(toJson((supportedModes == null ? Set.of(EnforcementMode.LEGACY_ONLY) : supportedModes)
                        .stream().map(Enum::name).toList()))
                .compatibilityStatus(compat.name())
                .compatibilityFindingsJson(toJson(findings))
                .lifecycleState(initialState.name())
                .verificationStatus(compat == CompatibilityStatus.COMPATIBLE ? "REGISTERED_UNVERIFIED" : "INCOMPATIBLE")
                .securityRevision(revisionService.incrementRevision(RevisionType.ADAPTER, null, null, actor))
                .registeredBy(actor == null ? "SYSTEM" : actor)
                .build();
        DomainAdapterEntity saved = adapterRepository.save(entity);
        emitAdapterOutbox("ADAPTER_REGISTERED", saved.getId(), saved.getDomainId(), saved.getLifecycleState());
        return saved;
    }

    @Transactional
    public DomainAdapterEntity validateCompatibility(String adapterId, String actor) {
        DomainAdapterEntity entity = getAdapter(adapterId);
        Set<String> requiredContext = fromJsonSet(entity.getRequiredContextJson());
        Set<String> obligations = fromJsonSet(entity.getSupportedObligationsJson());
        List<String> findings = evaluateCompatibilityFindings(requiredContext, obligations);
        CompatibilityStatus compat = findings.isEmpty() ? CompatibilityStatus.COMPATIBLE : CompatibilityStatus.INCOMPATIBLE;
        entity.setCompatibilityStatus(compat.name());
        entity.setCompatibilityFindingsJson(toJson(findings));
        if (compat == CompatibilityStatus.INCOMPATIBLE) {
            entity.setLifecycleState(AdapterLifecycleState.INCOMPATIBLE.name());
            entity.setVerificationStatus("INCOMPATIBLE");
        } else if (AdapterLifecycleState.REGISTERED.name().equals(entity.getLifecycleState())
                || AdapterLifecycleState.DISCOVERED.name().equals(entity.getLifecycleState())) {
            entity.setLifecycleState(AdapterLifecycleState.SHADOW_READY.name());
            entity.setVerificationStatus("IMPLEMENTED_SHADOW_READY");
        }
        entity.setUpdatedAt(Instant.now());
        DomainAdapterEntity saved = adapterRepository.save(entity);
        emitAdapterOutbox("ADAPTER_COMPATIBILITY_CHANGED", saved.getId(), saved.getDomainId(), saved.getCompatibilityStatus());
        return saved;
    }

    @Transactional
    public DomainAdapterEntity transitionLifecycle(String adapterId, AdapterLifecycleState targetState, String actor) {
        DomainAdapterEntity entity = getAdapter(adapterId);
        if ((targetState == AdapterLifecycleState.PILOT_ELIGIBLE || targetState == AdapterLifecycleState.ACTIVE)
                && !CompatibilityStatus.COMPATIBLE.name().equals(entity.getCompatibilityStatus())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.DOMAIN_ADAPTER_INCOMPATIBLE,
                    "Incompatible adapter cannot advance to " + targetState);
        }
        entity.setLifecycleState(targetState.name());
        entity.setVerificationStatus(switch (targetState) {
            case ACTIVE -> "VERIFIED_ACTIVE";
            case PILOT_ELIGIBLE -> "PARITY_VERIFIED_PILOT_ELIGIBLE";
            case PARITY_VERIFIED -> "PARITY_VERIFIED";
            case SHADOW_READY -> "IMPLEMENTED_SHADOW_READY";
            case SUSPENDED -> "SUSPENDED";
            case INCOMPATIBLE -> "INCOMPATIBLE";
            case RETIRED -> "RETIRED";
            default -> "UNVERIFIED";
        });
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        entity.setUpdatedAt(Instant.now());
        return adapterRepository.save(entity);
    }

    @Transactional
    public DomainAdapterEntity suspendAdapter(String adapterId, String reason, String actor) {
        DomainAdapterEntity saved = transitionLifecycle(adapterId, AdapterLifecycleState.SUSPENDED, actor);
        emitAdapterOutbox("ADAPTER_SUSPENDED", saved.getId(), saved.getDomainId(), reason == null ? "SUSPENDED" : reason);
        return saved;
    }

    public boolean supportsOperation(DomainAdapterEntity adapter, String resourceType, String action, String permission) {
        if (adapter == null) return false;
        Set<String> resources = fromJsonSet(adapter.getSupportedResourcesJson());
        Set<String> actions = fromJsonSet(adapter.getSupportedActionsJson());
        Set<String> permissions = fromJsonSet(adapter.getSupportedPermissionsJson());
        boolean resOk = resourceType != null && resources.contains(resourceType);
        boolean actOk = action != null && actions.contains(action);
        boolean permOk = permission == null || permission.isBlank() || permissions.contains(permission);
        return resOk && actOk && permOk;
    }

    public Set<String> getSupportedObligations(DomainAdapterEntity adapter) {
        return adapter == null ? Set.of() : fromJsonSet(adapter.getSupportedObligationsJson());
    }

    private List<String> evaluateCompatibilityFindings(Set<String> requiredContext, Set<String> obligations) {
        List<String> findings = new ArrayList<>();
        if (requiredContext == null || !APPROVED_CONTEXT_PROVIDERS.containsAll(requiredContext)) {
            findings.add("UNSUPPORTED_CONTEXT_PROVIDER");
        }
        if (obligations != null && !obligationRegistry.supportedCodes().containsAll(obligations)) {
            findings.add("UNSUPPORTED_OBLIGATION_DECLARATION");
        }
        return findings;
    }

    private void emitAdapterOutbox(String eventType, String adapterId, String domainId, String status) {
        outboxEvents.save(ProcessingOutboxEventEntity.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .aggregateType("DOMAIN_ADAPTER")
                .aggregateId(adapterId)
                .payloadJson(toJson(Map.of("adapterId", adapterId, "domainId", domainId, "status", status)))
                .status("PENDING")
                .createdAt(Instant.now())
                .build());
    }

    public Set<String> fromJsonSet(String json) {
        try {
            return new LinkedHashSet<>(objectMapper.readValue(json, new TypeReference<List<String>>() {}));
        } catch (Exception ex) {
            return Set.of();
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Adapter JSON serialization failed", ex);
        }
    }
}

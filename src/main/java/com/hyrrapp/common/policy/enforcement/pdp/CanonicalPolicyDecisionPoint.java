package com.hyrrapp.common.policy.enforcement.pdp;

import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.iam.performance.AuthorizationPerformanceMetrics;
import com.hyrrapp.common.policy.PolicyEvaluationEngine;
import com.hyrrapp.common.policy.PolicyEvaluationEngine.AuthoritativeEvaluation;
import com.hyrrapp.common.policy.PolicyEvaluationEngine.Completeness;
import com.hyrrapp.common.policy.PolicyEvaluationModels;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.cache.EnforcementCacheService;
import com.hyrrapp.common.policy.enforcement.context.TrustedContextResolutionService;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.CompatibilityStatus;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ExecutionMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.SecurityRevisions;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.TrustedContext;
import com.hyrrapp.common.policy.enforcement.obligation.MandatoryObligationRegistry;
import com.hyrrapp.common.policy.enforcement.revision.SecurityRevisionService;
import com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService;
import com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService.VerifiedReleaseSnapshot;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.CONTRACT_VERSION;

/**
 * Canonical Policy Decision Point (PDP — Part C Section 19).
 * Evaluates trusted requests against verified active policy releases, enforces explicit deny
 * precedence, verifies security revisions, and resolves mandatory obligations without
 * performing business state mutations.
 */
@Service
@RequiredArgsConstructor
public class CanonicalPolicyDecisionPoint {

    private static final Duration DECISION_VALIDITY = Duration.ofSeconds(60);

    private final TrustedContextResolutionService contextResolver;
    private final PersistentPolicyGovernanceService governanceService;
    private final DomainAdapterRegistryService adapterRegistry;
    private final MandatoryObligationRegistry obligationRegistry;
    private final SecurityRevisionService revisionService;
    private final EnforcementCacheService cacheService;
    private final EnterpriseAuditIntegrityService auditService;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;

    @Autowired(required = false)
    private AuthorizationPerformanceMetrics performanceMetrics;

    private final PolicyEvaluationEngine evaluator = new PolicyEvaluationEngine();

    public EnforcementDecision evaluate(EnforcementRequest request, EnforcementMode activeMode) {
        long startedNanos = System.nanoTime();
        if (performanceMetrics != null) performanceMetrics.begin();
        EnforcementDecision result = null;
        boolean failed = false;
        try {
            result = evaluateInternal(request, activeMode);
            return result;
        } catch (RuntimeException | Error ex) {
            failed = true;
            throw ex;
        } finally {
            if (performanceMetrics != null) {
                try {
                    performanceMetrics.finish(startedNanos, result, failed);
                } catch (RuntimeException ignored) {
                    // Telemetry must not change an authorization result.
                }
            }
        }
    }

    private EnforcementDecision evaluateInternal(EnforcementRequest request, EnforcementMode activeMode) {
        Timer.Sample sample = meterRegistry != null ? Timer.start(meterRegistry) : null;
        Instant now = Instant.now();
        String decisionId = UUID.randomUUID().toString();
        String correlationId = request != null && request.correlationId() != null ? request.correlationId() : decisionId;

        try {
            if (request == null || !CONTRACT_VERSION.equals(request.contractVersion())
                    || request.requestId() == null || request.requestId().isBlank()
                    || request.domainId() == null || request.domainId().isBlank()
                    || request.resourceType() == null || request.resourceType().isBlank()
                    || request.requestedAction() == null || request.requestedAction().isBlank()) {
                return failDecision(decisionId, correlationId, Outcome.INDETERMINATE, Completeness.INVALID_CONTEXT,
                        "AUTHORIZATION_CONTEXT_INVALID", null, 0L, null, null, null, 0L, now,
                        request == null ? ExecutionMode.AUTHORITATIVE : request.executionMode(), activeMode);
            }

            ExecutionMode mode = request.executionMode() != null ? request.executionMode() : ExecutionMode.AUTHORITATIVE;
            // Simulation mode must NEVER yield authoritative enforcement decisions.
            if (mode == ExecutionMode.SIMULATION) {
                return failDecision(decisionId, correlationId, Outcome.DENY, Completeness.COMPLETE,
                        "SIMULATION_NON_AUTHORITATIVE", null, 0L, null, null, null, 0L, now, mode, activeMode);
            }

            Optional<DomainAdapterEntity> adapterOpt = adapterRegistry.findByDomain(request.domainId());
            if (adapterOpt.isEmpty()) {
                return failDecision(decisionId, correlationId, Outcome.INDETERMINATE, Completeness.UNSUPPORTED,
                        "DOMAIN_ADAPTER_UNAVAILABLE", null, 0L, null, null, null, 0L, now, mode, activeMode);
            }
            DomainAdapterEntity adapter = adapterOpt.get();
            if (!CompatibilityStatus.COMPATIBLE.name().equals(adapter.getCompatibilityStatus())) {
                return failDecision(decisionId, correlationId, Outcome.INDETERMINATE, Completeness.UNSUPPORTED,
                        "DOMAIN_ADAPTER_INCOMPATIBLE", null, 0L, adapter.getId(), adapter.getAdapterVersion(),
                        null, 0L, now, mode, activeMode);
            }
            if (!adapterRegistry.supportsOperation(adapter, request.resourceType(), request.requestedAction(), request.canonicalPermission())) {
                return failDecision(decisionId, correlationId, Outcome.INDETERMINATE, Completeness.UNSUPPORTED,
                        "UNSUPPORTED_ADAPTER_OPERATION", null, 0L, adapter.getId(), adapter.getAdapterVersion(),
                        null, 0L, now, mode, activeMode);
            }

            Long tenantScope = request.tenantId() != null ? request.tenantId() : request.companyId();
            Optional<VerifiedReleaseSnapshot> releaseOpt;
            try {
                releaseOpt = governanceService.resolveActiveSnapshot(tenantScope);
            } catch (RuntimeException ex) {
                return failDecision(decisionId, correlationId, Outcome.INDETERMINATE, Completeness.STALE,
                        "POLICY_SNAPSHOT_INVALID", null, 0L, adapter.getId(), adapter.getAdapterVersion(),
                        null, 0L, now, mode, activeMode);
            }
            if (releaseOpt.isEmpty()) {
                return failDecision(decisionId, correlationId, Outcome.INDETERMINATE, Completeness.INCOMPLETE,
                        "POLICY_RELEASE_UNAVAILABLE", null, 0L, adapter.getId(), adapter.getAdapterVersion(),
                        null, 0L, now, mode, activeMode);
            }
            VerifiedReleaseSnapshot snapshot = releaseOpt.get();

            TrustedContext trustedContext = contextResolver.resolve(request, snapshot.sequenceNumber());
            if (!trustedContext.complete()) {
                return failDecision(decisionId, correlationId, Outcome.INDETERMINATE, Completeness.INCOMPLETE,
                        String.join(",", trustedContext.contextIssues()), snapshot.releaseId(), snapshot.sequenceNumber(),
                        adapter.getId(), adapter.getAdapterVersion(), trustedContext.revisions(),
                        trustedContext.resource().resourceRevision(), now, mode, activeMode);
            }

            if (request.expectedPolicyRevision() != null && request.expectedPolicyRevision() > snapshot.sequenceNumber()) {
                return failDecision(decisionId, correlationId, Outcome.INDETERMINATE, Completeness.STALE,
                        "POLICY_REVISION_STALE", snapshot.releaseId(), snapshot.sequenceNumber(),
                        adapter.getId(), adapter.getAdapterVersion(), trustedContext.revisions(),
                        trustedContext.resource().resourceRevision(), now, mode, activeMode);
            }
            if (!revisionService.isFresh(request.expectedSecurityRevisions(), trustedContext.revisions())) {
                return failDecision(decisionId, correlationId, Outcome.INDETERMINATE, Completeness.STALE,
                        "AUTHORIZATION_DECISION_STALE", snapshot.releaseId(), snapshot.sequenceNumber(),
                        adapter.getId(), adapter.getAdapterVersion(), trustedContext.revisions(),
                        trustedContext.resource().resourceRevision(), now, mode, activeMode);
            }

            // Explicit deny on principal permission grants always wins over policy permits.
            if (request.canonicalPermission() != null && trustedContext.explicitDenies().contains(request.canonicalPermission())) {
                return failDecision(decisionId, correlationId, Outcome.DENY, Completeness.COMPLETE,
                        "EXPLICIT_PERMISSION_DENY", snapshot.releaseId(), snapshot.sequenceNumber(),
                        adapter.getId(), adapter.getAdapterVersion(), trustedContext.revisions(),
                        trustedContext.resource().resourceRevision(), now, mode, activeMode);
            }

            String cacheKey = cacheService.buildDecisionKey(
                    mode,
                    trustedContext.tenant().tenantId(),
                    trustedContext.principal().authenticatedPrincipalId(),
                    trustedContext.tenant().organizationScopeId(),
                    request.resourceType(),
                    request.resourceId(),
                    trustedContext.resource().resourceRevision(),
                    request.requestedAction(),
                    snapshot.sequenceNumber(),
                    trustedContext.revisions(),
                    PolicyEvaluationEngine.EVALUATOR_VERSION,
                    adapter.getAdapterVersion());

            if (mode == ExecutionMode.AUTHORITATIVE) {
                Optional<EnforcementDecision> cached = cacheService.getVerifiedAuthoritativeDecision(
                        cacheKey,
                        trustedContext.tenant().tenantId(),
                        trustedContext.principal().authenticatedPrincipalId(),
                        snapshot.sequenceNumber(),
                        trustedContext.revisions());
                if (cached.isPresent()) {
                    return cached.get();
                }
            }

            boolean baselineOk = trustedContext.principal().accountEligible()
                    && trustedContext.principal().sessionValid()
                    && (!trustedContext.tenant().tenantRequired()
                    || (trustedContext.tenant().membershipVerified() && trustedContext.tenant().companyEligible()));

            PolicyEvaluationModels.Request evalRequest = new PolicyEvaluationModels.Request(
                    String.valueOf(trustedContext.principal().authenticatedPrincipalId()),
                    trustedContext.tenant().tenantId(),
                    request.resourceType(),
                    request.resourceId(),
                    request.requestedAction(),
                    baselineOk,
                    trustedContext.resource().attributes(),
                    now);

            AuthoritativeEvaluation eval = evaluator.evaluateAuthoritative(
                    evalRequest, snapshot.definitions(), true, trustedContext.complete());

            Set<String> adapterObligations = adapterRegistry.getSupportedObligations(adapter);
            if (!obligationRegistry.supportsAll(eval.obligations(), adapterObligations)) {
                return failDecision(decisionId, correlationId, Outcome.DENY, Completeness.UNSUPPORTED,
                        "MANDATORY_OBLIGATION_UNSUPPORTED", snapshot.releaseId(), snapshot.sequenceNumber(),
                        adapter.getId(), adapter.getAdapterVersion(), trustedContext.revisions(),
                        trustedContext.resource().resourceRevision(), now, mode, activeMode);
            }

            List<String> restrictions = new ArrayList<>();
            if (trustedContext.tenant().tenantRequired()) {
                restrictions.add("TENANT_ISOLATION:" + trustedContext.tenant().tenantId());
            }
            if (!trustedContext.resource().restrictedFields().isEmpty()) {
                restrictions.add("FIELD_RESTRICTIONS:" + trustedContext.resource().restrictedFields().size());
            }

            EnforcementDecision decision = new EnforcementDecision(
                    decisionId,
                    eval.outcome(),
                    eval.completeness(),
                    snapshot.releaseId(),
                    snapshot.sequenceNumber(),
                    eval.evaluatorVersion(),
                    adapter.getId(),
                    adapter.getAdapterVersion(),
                    trustedContext.revisions(),
                    trustedContext.resource().resourceRevision(),
                    restrictions,
                    eval.obligations(),
                    List.of(),
                    now,
                    now.plus(DECISION_VALIDITY),
                    eval.reasonCode(),
                    "audit:" + correlationId,
                    correlationId,
                    mode,
                    activeMode,
                    CONTRACT_VERSION
            );

            if (mode == ExecutionMode.AUTHORITATIVE && decision.isAuthoritativeAllow()) {
                cacheService.cacheAuthoritativeDecision(cacheKey, decision);
            } else if (mode == ExecutionMode.SHADOW || mode == ExecutionMode.DIAGNOSTIC_PARITY) {
                cacheService.cacheShadowDiagnostic(cacheKey, decision);
            }

            recordAudit(request, decision);
            return decision;
        } finally {
            if (sample != null && meterRegistry != null) {
                sample.stop(meterRegistry.timer("hirrapp.authz.pdp.evaluate",
                        "domain", request != null && request.domainId() != null ? request.domainId() : "unknown"));
            }
        }
    }

    private EnforcementDecision failDecision(String decisionId,
                                             String correlationId,
                                             Outcome outcome,
                                             Completeness completeness,
                                             String reasonCode,
                                             String releaseId,
                                             long policyRevision,
                                             String adapterId,
                                             String adapterVersion,
                                             SecurityRevisions revisions,
                                             long resourceRevision,
                                             Instant now,
                                             ExecutionMode executionMode,
                                             EnforcementMode enforcementMode) {
        return new EnforcementDecision(
                decisionId,
                outcome,
                completeness,
                releaseId,
                policyRevision,
                PolicyEvaluationEngine.EVALUATOR_VERSION,
                adapterId,
                adapterVersion,
                revisions,
                resourceRevision,
                List.of(),
                List.of(),
                List.of(),
                now,
                now,
                reasonCode,
                "audit:" + correlationId,
                correlationId,
                executionMode,
                enforcementMode,
                CONTRACT_VERSION
        );
    }

    private void recordAudit(EnforcementRequest request, EnforcementDecision decision) {
        if (auditService == null) return;
        try {
            auditService.recordEvent(
                    RecordAuditEventRequest.builder()
                            .eventType("DISTRIBUTED_POLICY_DECISION")
                            .eventCategory("IAM_ENFORCEMENT")
                            .action(request.requestedAction())
                            .outcome(decision.outcome().name())
                            .targetResourceType(request.resourceType())
                            .targetResourceId(request.resourceId())
                            .companyId(request.tenantId())
                            .companyScope(request.tenantId() != null ? String.valueOf(request.tenantId()) : "PLATFORM")
                            .correlationId(request.correlationId())
                            .sourceComponent("CanonicalPolicyDecisionPoint")
                            .reason("PDP outcome=" + decision.outcome() + " reason=" + decision.reasonCode()
                                    + " mode=" + decision.executionMode())
                            .build(),
                    "principal:" + request.authenticatedPrincipalId(),
                    request.domainId());
        } catch (RuntimeException ignored) {
            // Audit persistence failure must not change a DENY to ALLOW; best-effort on diagnostics.
        }
    }
}

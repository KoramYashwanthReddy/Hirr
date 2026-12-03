package com.hyrrapp.common.policy.enforcement.pep;

import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.PolicyEvaluationEngine.Completeness;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.context.TrustedContextResolutionService;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.common.policy.enforcement.legacy.LegacyCompatibilityService;
import com.hyrrapp.common.policy.enforcement.legacy.LegacyCompatibilityService.LegacyDecision;
import com.hyrrapp.common.policy.enforcement.mode.EnforcementModeGovernanceService;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ExecutionMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ObligationOutcome;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.TrustedContext;
import com.hyrrapp.common.policy.enforcement.obligation.MandatoryObligationRegistry;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService;
import com.hyrrapp.common.policy.enforcement.pdp.CanonicalPolicyDecisionPoint;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.CONTRACT_VERSION;

/**
 * Canonical Policy Enforcement Point (PEP — Part C Section 20 & Part G).
 * Coordinates trusted context, mode governance, legacy vs canonical evaluation,
 * shadow isolation, dual-restrictive enforcement, decision replay protection,
 * and mandatory obligation execution.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CanonicalPolicyEnforcementPoint {

    private static final int MAX_REPLAY_WINDOW_SIZE = 10_000;

    private final CanonicalPolicyDecisionPoint pdp;
    private final EnforcementModeGovernanceService modeGovernance;
    private final DomainAdapterRegistryService adapterRegistry;
    private final TrustedContextResolutionService contextResolver;
    private final MandatoryObligationRegistry obligationRegistry;
    private final LegacyCompatibilityService legacyService;
    private final DecisionParityService parityService;

    private final Set<String> consumedDecisionIds = Collections.newSetFromMap(
            Collections.synchronizedMap(new LinkedHashMap<>() {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                    return size() > MAX_REPLAY_WINDOW_SIZE;
                }
            }));

    public EnforcementDecision enforce(EnforcementRequest request, Boolean explicitLegacyOutcome) {
        if (request == null || !CONTRACT_VERSION.equals(request.contractVersion())) {
            throw PolicyEnforcementException.badRequest(ErrorCode.AUTHORIZATION_CONTEXT_INVALID,
                    "Invalid or unsupported enforcement request contract");
        }
        if (request.executionMode() == ExecutionMode.SIMULATION) {
            throw PolicyEnforcementException.forbidden(ErrorCode.AUTHORIZATION_MODE_INVALID,
                    "Simulation requests cannot enter authoritative enforcement point");
        }

        Long tenantId = request.tenantId() != null ? request.tenantId() : request.companyId();
        EnforcementMode mode = modeGovernance.resolveEffectiveMode(
                request.domainId(), "hyrrapp-core", request.requestedAction(), request.resourceType(), tenantId);

        if (mode == EnforcementMode.RESTRICTED) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ENFORCEMENT_SECURITY_GATE_FAILED,
                    "Operation blocked: enforcement scope is in RESTRICTED mode");
        }

        TrustedContext context = contextResolver.resolve(request, 0L);
        if (!context.complete()) {
            throw PolicyEnforcementException.forbidden(ErrorCode.AUTHORIZATION_CONTEXT_INCOMPLETE,
                    "Incomplete trusted authorization context: " + String.join(",", context.contextIssues()));
        }

        LegacyDecision legacy = legacyService.evaluateLegacyEquivalent(request, context, explicitLegacyOutcome);
        if (legacy.securityDefectDetected()) {
            // Insecure legacy ALLOW must never bypass mandatory security invariants.
            if (mode == EnforcementMode.LEGACY_WITH_SHADOW || mode == EnforcementMode.LEGACY_ONLY) {
                runShadowComparisonSafely(request, context, legacy, mode);
            }
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                    "Legacy decision rejected: mandatory security invariant violated");
        }

        return switch (mode) {
            case LEGACY_ONLY, DISABLED -> enforceLegacyPath(request, context, legacy, mode);
            case LEGACY_WITH_SHADOW -> {
                runShadowComparisonSafely(request, context, legacy, mode);
                yield enforceLegacyPath(request, context, legacy, mode);
            }
            case DUAL_RESTRICTIVE -> enforceDualRestrictive(request, context, legacy, mode);
            case CANONICAL_PILOT, CANONICAL_ENFORCED -> enforceCanonicalPath(request, context, mode);
            case RESTRICTED -> throw PolicyEnforcementException.forbidden(
                    ErrorCode.ENFORCEMENT_SECURITY_GATE_FAILED, "Restricted enforcement mode");
        };
    }

    public void assertDecisionNotReplayed(EnforcementDecision decision) {
        if (decision == null || decision.decisionId() == null) {
            throw PolicyEnforcementException.forbidden(ErrorCode.AUTHORIZATION_DECISION_INVALID, "Missing decision");
        }
        if (decision.validUntil() == null || decision.validUntil().isBefore(Instant.now())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.AUTHORIZATION_DECISION_STALE, "Authorization decision expired");
        }
        if (!consumedDecisionIds.add(decision.decisionId())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.AUTHORIZATION_DECISION_INVALID, "Authorization decision replay detected");
        }
    }

    private EnforcementDecision enforceLegacyPath(
            EnforcementRequest request,
            TrustedContext context,
            LegacyDecision legacy,
            EnforcementMode mode) {
        if (legacy.outcome() != Outcome.ALLOW) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                    "Access denied by legacy enforcement (" + legacy.reasonCode() + ")");
        }
        return new EnforcementDecision(
                java.util.UUID.randomUUID().toString(),
                Outcome.ALLOW,
                Completeness.COMPLETE,
                null,
                0L,
                "LEGACY-" + legacy.legacyVersion(),
                "adapter-" + request.domainId(),
                "1.0.0",
                context.revisions(),
                context.resource().resourceRevision(),
                List.of(),
                legacy.obligations(),
                List.of(),
                Instant.now(),
                Instant.now().plusSeconds(60),
                legacy.reasonCode(),
                "legacy:" + request.correlationId(),
                request.correlationId(),
                ExecutionMode.AUTHORITATIVE,
                mode,
                CONTRACT_VERSION
        );
    }

    private EnforcementDecision enforceDualRestrictive(
            EnforcementRequest request,
            TrustedContext context,
            LegacyDecision legacy,
            EnforcementMode mode) {
        if (legacy.outcome() != Outcome.ALLOW) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                    "Dual-restrictive enforcement denied by legacy check");
        }
        return enforceCanonicalPath(request, context, mode);
    }

    private EnforcementDecision enforceCanonicalPath(
            EnforcementRequest request,
            TrustedContext context,
            EnforcementMode mode) {
        EnforcementRequest authRequest = new EnforcementRequest(
                request.requestId(), request.correlationId(), request.authenticatedPrincipalId(),
                request.actingPrincipalId(), request.machineIdentity(), request.sessionReference(),
                request.authenticationAssurance(), request.tenantId(), request.companyId(),
                request.organizationScopeId(), request.domainId(), request.enforcementPointId(),
                request.resourceType(), request.resourceId(), request.expectedResourceRevision(),
                request.requestedAction(), request.canonicalPermission(), request.trustedAttributes(),
                request.expectedPolicyRevision(), request.expectedSecurityRevisions(),
                ExecutionMode.AUTHORITATIVE, request.contractVersion(), request.purpose(),
                request.stepUpSatisfied(), request.approvalVerified(), request.legacyAuthorizedHint());

        EnforcementDecision decision = pdp.evaluate(authRequest, mode);
        if (!decision.isAuthoritativeAllow()) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                    "Canonical policy enforcement denied: " + decision.reasonCode());
        }
        assertDecisionNotReplayed(decision);

        Set<String> adapterObligations = adapterRegistry.findByDomain(request.domainId())
                .map(adapterRegistry::getSupportedObligations)
                .orElse(Set.of());
        List<ObligationOutcome> obligationOutcomes = obligationRegistry.enforce(
                decision.mandatoryObligations(), authRequest, context, adapterObligations);

        return new EnforcementDecision(
                decision.decisionId(), decision.outcome(), decision.completeness(), decision.policyReleaseId(),
                decision.policyRevision(), decision.evaluatorVersion(), decision.adapterId(), decision.adapterVersion(),
                decision.securityRevisions(), decision.resourceRevision(), decision.applicableRestrictions(),
                decision.mandatoryObligations(), obligationOutcomes, decision.validFrom(), decision.validUntil(),
                decision.reasonCode(), decision.evidenceReference(), decision.correlationId(),
                decision.executionMode(), decision.enforcementMode(), decision.contractVersion());
    }

    private void runShadowComparisonSafely(
            EnforcementRequest request,
            TrustedContext context,
            LegacyDecision legacy,
            EnforcementMode mode) {
        try {
            EnforcementRequest shadowReq = new EnforcementRequest(
                    request.requestId(), request.correlationId(), request.authenticatedPrincipalId(),
                    request.actingPrincipalId(), request.machineIdentity(), request.sessionReference(),
                    request.authenticationAssurance(), request.tenantId(), request.companyId(),
                    request.organizationScopeId(), request.domainId(), request.enforcementPointId(),
                    request.resourceType(), request.resourceId(), request.expectedResourceRevision(),
                    request.requestedAction(), request.canonicalPermission(), request.trustedAttributes(),
                    request.expectedPolicyRevision(), request.expectedSecurityRevisions(),
                    ExecutionMode.SHADOW, request.contractVersion(), request.purpose(),
                    false, false, request.legacyAuthorizedHint());
            EnforcementDecision shadowDecision = pdp.evaluate(shadowReq, mode);
            parityService.recordShadowAndCompare(shadowReq, context, legacy, shadowDecision, false);
        } catch (RuntimeException ex) {
            log.warn("Shadow authorization evaluation failed for domain={} corr={}: {}",
                    request.domainId(), request.correlationId(), ex.getMessage());
        }
    }
}

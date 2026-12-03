package com.hyrrapp.common.policy.enforcement;

import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.contextauth.ContextualAuthorizationModels.Assurance;
import com.hyrrapp.common.policy.PolicyEvaluationEngine;
import com.hyrrapp.common.policy.PolicyEvaluationEngine.AuthoritativeEvaluation;
import com.hyrrapp.common.policy.PolicyEvaluationEngine.Completeness;
import com.hyrrapp.common.policy.PolicyEvaluationModels;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;
import com.hyrrapp.common.policy.PolicyRegistryModels.*;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.cache.EnforcementCacheService;
import com.hyrrapp.common.policy.enforcement.context.TrustedContextResolutionService;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.*;
import com.hyrrapp.common.policy.enforcement.obligation.MandatoryObligationRegistry;
import com.hyrrapp.common.policy.enforcement.pdp.CanonicalPolicyDecisionPoint;
import com.hyrrapp.common.policy.enforcement.revision.SecurityRevisionService;
import com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService;
import com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService.VerifiedReleaseSnapshot;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.ReleaseState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CanonicalPolicyEvaluationAndPdpTest {

    @Mock private TrustedContextResolutionService contextResolver;
    @Mock private PersistentPolicyGovernanceService governanceService;
    @Mock private DomainAdapterRegistryService adapterRegistry;
    @Mock private SecurityRevisionService revisionService;
    @Mock private EnforcementCacheService cacheService;
    @Mock private EnterpriseAuditIntegrityService auditService;

    private MandatoryObligationRegistry obligationRegistry;
    private CanonicalPolicyDecisionPoint pdp;
    private final PolicyEvaluationEngine engine = new PolicyEvaluationEngine();

    @BeforeEach
    void setUp() {
        obligationRegistry = new MandatoryObligationRegistry(auditService);
        pdp = new CanonicalPolicyDecisionPoint(
                contextResolver, governanceService, adapterRegistry,
                obligationRegistry, revisionService, cacheService, auditService);
    }

    @Test
    void authoritativeEvaluatorSupportsOperatorsAndEnforcesExplicitDeny() {
        Definition permit = new Definition("p1", "iam", "jobs-pub", Scope.COMPANY, 10L, Classification.AUTHORIZATION,
                Effect.PERMIT, Map.of("resourceType", "job_posting", "action", "publish"),
                List.of(new Condition("region", "in", "IN,US"), new Condition("tier", "not_equals", "SUSPENDED")),
                List.of("AUDIT_LOG"), Lifecycle.VALIDATED, 1L);
        Definition deny = new Definition("p2", "iam", "jobs-block", Scope.COMPANY, 10L, Classification.AUTHORIZATION,
                Effect.DENY, Map.of("resourceType", "job_posting", "action", "publish"),
                List.of(new Condition("blocked", "equals", "true")), List.of(), Lifecycle.VALIDATED, 1L);

        PolicyEvaluationModels.Request okReq = new PolicyEvaluationModels.Request(
                "7", 10L, "job_posting", "100", "publish", true, Map.of("region", "IN", "tier", "PRO"), Instant.now());
        AuthoritativeEvaluation allowed = engine.evaluateAuthoritative(okReq, List.of(permit, deny), true, true);
        assertEquals(Outcome.ALLOW, allowed.outcome());
        assertEquals(Completeness.COMPLETE, allowed.completeness());
        assertTrue(allowed.obligations().contains("AUDIT_LOG"));

        PolicyEvaluationModels.Request blockedReq = new PolicyEvaluationModels.Request(
                "7", 10L, "job_posting", "100", "publish", true,
                Map.of("region", "IN", "tier", "PRO", "blocked", "true"), Instant.now());
        AuthoritativeEvaluation denied = engine.evaluateAuthoritative(blockedReq, List.of(permit, deny), true, true);
        assertEquals(Outcome.DENY, denied.outcome());
        assertEquals("EXPLICIT_POLICY_DENY", denied.reasonCode());
    }

    @Test
    void authoritativeEvaluatorRejectsUnsupportedConditionAndIncompleteContext() {
        Definition badCond = new Definition("p-bad", "iam", "bad", Scope.COMPANY, 10L, Classification.AUTHORIZATION,
                Effect.PERMIT, Map.of("resourceType", "job_posting", "action", "publish"),
                List.of(new Condition("script", "regex_eval", ".*")), List.of(), Lifecycle.VALIDATED, 1L);
        PolicyEvaluationModels.Request req = new PolicyEvaluationModels.Request(
                "7", 10L, "job_posting", "100", "publish", true, Map.of("script", "x"), Instant.now());

        AuthoritativeEvaluation unsupported = engine.evaluateAuthoritative(req, List.of(badCond), true, true);
        assertEquals(Outcome.INDETERMINATE, unsupported.outcome());
        assertEquals(Completeness.UNSUPPORTED, unsupported.completeness());

        AuthoritativeEvaluation incomplete = engine.evaluateAuthoritative(req, List.of(badCond), true, false);
        assertEquals(Outcome.INDETERMINATE, incomplete.outcome());
        assertEquals(Completeness.INCOMPLETE, incomplete.completeness());
    }

    @Test
    void pdpRejectsSimulationModeAndUnsupportedMandatoryObligation() {
        EnforcementRequest simReq = baseRequest(ExecutionMode.SIMULATION);
        EnforcementDecision simDecision = pdp.evaluate(simReq, EnforcementMode.CANONICAL_PILOT);
        assertEquals(Outcome.DENY, simDecision.outcome());
        assertEquals("SIMULATION_NON_AUTHORITATIVE", simDecision.reasonCode());

        DomainAdapterEntity adapter = compatibleAdapter();
        when(adapterRegistry.findByDomain("jobs")).thenReturn(Optional.of(adapter));
        when(adapterRegistry.supportsOperation(adapter, "job_posting", "publish", "jobs.posting.publish")).thenReturn(true);
        when(adapterRegistry.getSupportedObligations(adapter)).thenReturn(Set.of("AUDIT_LOG"));

        Definition permitWithUnsupportedOb = new Definition("p1", "iam", "jobs-pub", Scope.COMPANY, 10L,
                Classification.AUTHORIZATION, Effect.PERMIT, Map.of("resourceType", "job_posting", "action", "publish"),
                List.of(), List.of("CUSTOM_UNSUPPORTED_OBLIGATION"), Lifecycle.VALIDATED, 1L);
        when(governanceService.resolveActiveSnapshot(10L)).thenReturn(Optional.of(new VerifiedReleaseSnapshot(
                "rel-1", 10L, 1L, "digest", PolicyEvaluationEngine.EVALUATOR_VERSION,
                ReleaseState.ACTIVE, List.of(permitWithUnsupportedOb), Instant.now())));
        when(contextResolver.resolve(any(), eq(1L))).thenReturn(completeContext(Set.of()));
        when(revisionService.isFresh(any(), any())).thenReturn(true);
        when(cacheService.buildDecisionKey(any(), any(), any(), any(), any(), any(), anyLong(), any(), anyLong(), any(), any(), any()))
                .thenReturn("hirr:authz:decision:test");
        when(cacheService.getVerifiedAuthoritativeDecision(anyString(), any(), any(), anyLong(), any()))
                .thenReturn(Optional.empty());

        EnforcementDecision decision = pdp.evaluate(baseRequest(ExecutionMode.AUTHORITATIVE), EnforcementMode.CANONICAL_PILOT);
        assertEquals(Outcome.DENY, decision.outcome());
        assertEquals("MANDATORY_OBLIGATION_UNSUPPORTED", decision.reasonCode());
    }

    @Test
    void pdpEnforcesExplicitPermissionDenyAndStalePolicyRevision() {
        DomainAdapterEntity adapter = compatibleAdapter();
        when(adapterRegistry.findByDomain("jobs")).thenReturn(Optional.of(adapter));
        when(adapterRegistry.supportsOperation(adapter, "job_posting", "publish", "jobs.posting.publish")).thenReturn(true);
        when(governanceService.resolveActiveSnapshot(10L)).thenReturn(Optional.of(new VerifiedReleaseSnapshot(
                "rel-1", 10L, 1L, "digest", PolicyEvaluationEngine.EVALUATOR_VERSION,
                ReleaseState.ACTIVE, List.of(), Instant.now())));
        when(contextResolver.resolve(any(), eq(1L))).thenReturn(completeContext(Set.of("jobs.posting.publish")));
        when(revisionService.isFresh(any(), any())).thenReturn(true);

        EnforcementDecision explicitDeny = pdp.evaluate(baseRequest(ExecutionMode.AUTHORITATIVE), EnforcementMode.CANONICAL_PILOT);
        assertEquals(Outcome.DENY, explicitDeny.outcome());
        assertEquals("EXPLICIT_PERMISSION_DENY", explicitDeny.reasonCode());

        EnforcementRequest staleReq = new EnforcementRequest(
                "req-2", "corr-2", 7L, 7L, null, null, Assurance.PASSWORD, 10L, 10L, null,
                "jobs", "ep:jobs:http:publish", "job_posting", "100", 1L, "publish",
                "jobs.posting.publish", Map.of(), 99L, null, ExecutionMode.AUTHORITATIVE,
                CanonicalEnforcementModels.CONTRACT_VERSION, "OPERATIONAL", false, false, true);
        EnforcementDecision staleDecision = pdp.evaluate(staleReq, EnforcementMode.CANONICAL_PILOT);
        assertEquals(Outcome.INDETERMINATE, staleDecision.outcome());
        assertEquals(Completeness.STALE, staleDecision.completeness());
        assertEquals("POLICY_REVISION_STALE", staleDecision.reasonCode());
    }

    private DomainAdapterEntity compatibleAdapter() {
        return DomainAdapterEntity.builder()
                .id("adapter-jobs").domainId("jobs").adapterVersion("1.0.0")
                .compatibilityStatus("COMPATIBLE").lifecycleState("ACTIVE").build();
    }

    private TrustedContext completeContext(Set<String> explicitDenies) {
        return new TrustedContext(
                new PrincipalContext(7L, 7L, null, "sess-1", Assurance.MFA, true, true, Set.of("CORE_SYSTEM:USER")),
                new TenantContext(10L, 10L, null, "COMPANY_ADMIN", true, true, true),
                new ResourceContext("job_posting", "100", 10L, 7L, 1L, "ACTIVE", Set.of(), Map.of(), Set.of()),
                Set.of("COMPANY:COMPANY_ADMIN"), Set.of("jobs.posting.publish"), explicitDenies,
                true, false, true, new SecurityRevisions(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1),
                true, List.of(), Instant.now());
    }

    private EnforcementRequest baseRequest(ExecutionMode mode) {
        return new EnforcementRequest(
                "req-1", "corr-1", 7L, 7L, null, "sess-1", Assurance.MFA, 10L, 10L, null,
                "jobs", "ep:jobs:http:publish", "job_posting", "100", 1L, "publish",
                "jobs.posting.publish", Map.of(), 1L, null, mode,
                CanonicalEnforcementModels.CONTRACT_VERSION, "OPERATIONAL", true, true, true);
    }
}

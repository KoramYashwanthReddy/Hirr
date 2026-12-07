package com.hyrrapp.common.policy.enforcement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.contextauth.ContextualAuthorizationModels.Assurance;
import com.hyrrapp.common.policy.PolicyEvaluationEngine.Completeness;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.context.TrustedContextResolutionService;
import com.hyrrapp.common.policy.enforcement.distribution.PolicyDistributionService;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementModeConfigEntity;
import com.hyrrapp.common.policy.enforcement.legacy.LegacyCompatibilityService;
import com.hyrrapp.common.policy.enforcement.legacy.LegacyCompatibilityService.LegacyDecision;
import com.hyrrapp.common.policy.enforcement.mode.EnforcementModeGovernanceService;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.*;
import com.hyrrapp.common.policy.enforcement.obligation.MandatoryObligationRegistry;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService.ParityCoverageReport;
import com.hyrrapp.common.policy.enforcement.parity.EnforcementDiscrepancyService;
import com.hyrrapp.common.policy.enforcement.pdp.CanonicalPolicyDecisionPoint;
import com.hyrrapp.common.policy.enforcement.pep.CanonicalPolicyEnforcementPoint;
import com.hyrrapp.common.policy.enforcement.repository.EnforcementModeConfigRepository;
import com.hyrrapp.common.policy.enforcement.repository.EnforcementModeHistoryRepository;
import com.hyrrapp.common.policy.enforcement.revision.SecurityRevisionService;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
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
class PepAdapterModeAndObligationSecurityTest {

    @Mock private CanonicalPolicyDecisionPoint pdp;
    @Mock private DomainAdapterRegistryService adapterRegistry;
    @Mock private TrustedContextResolutionService contextResolver;
    @Mock private LegacyCompatibilityService legacyService;
    @Mock private DecisionParityService parityService;
    @Mock private EnterpriseAuditIntegrityService auditService;
    @Mock private EnforcementModeConfigRepository modeConfigRepo;
    @Mock private EnforcementModeHistoryRepository modeHistoryRepo;
    @Mock private PolicyDistributionService distributionService;
    @Mock private EnforcementDiscrepancyService discrepancyService;
    @Mock private SecurityRevisionService revisionService;
    @Mock private ProcessingOutboxEventRepository outboxRepo;

    private MandatoryObligationRegistry obligationRegistry;
    private EnforcementModeGovernanceService modeGovernance;
    private CanonicalPolicyEnforcementPoint pep;

    @BeforeEach
    void setUp() {
        obligationRegistry = new MandatoryObligationRegistry(auditService);
        modeGovernance = new EnforcementModeGovernanceService(
                modeConfigRepo, modeHistoryRepo, adapterRegistry, distributionService,
                parityService, discrepancyService, revisionService, outboxRepo, new ObjectMapper());
        pep = new CanonicalPolicyEnforcementPoint(
                pdp, modeGovernance, adapterRegistry, contextResolver,
                obligationRegistry, legacyService, parityService);
    }

    @Test
    void unauthorizedShadowToPilotPromotionIsBlockedWhenParityOrSecurityFails() {
        when(adapterRegistry.findByDomain("jobs")).thenReturn(Optional.of(
                DomainAdapterEntity.builder().id("adapter-jobs").domainId("jobs").adapterVersion("1.0.0")
                        .compatibilityStatus("COMPATIBLE").lifecycleState("SHADOW_READY").build()));
        when(discrepancyService.countUnresolvedSecurityBlockers("jobs", 10L)).thenReturn(2L);
        when(parityService.computeCoverage("jobs", 10L)).thenReturn(new ParityCoverageReport(
                "jobs", 0, 0, 0, 0, 0, 0, 0, 0, 0.0, 0.0, 2L, false, List.of("NO_SHADOW_COMPARISONS_RECORDED")));
        when(distributionService.requireVerifiedSnapshotForEnforcement(10L)).thenThrow(new RuntimeException("missing"));

        assertThrows(PolicyEnforcementException.class, () -> modeGovernance.transitionMode(
                "jobs", "hyrrapp-core", "publish", "job_posting", 10L,
                EnforcementMode.CANONICAL_PILOT, "cohort-a", "promote", null, "admin"));
    }

    @Test
    void companyPilotCannotUseAnotherCompanysParityEvidence() {
        when(adapterRegistry.findByDomain("jobs")).thenReturn(Optional.of(
                DomainAdapterEntity.builder().id("adapter-jobs").domainId("jobs").adapterVersion("1.0.0")
                        .compatibilityStatus("COMPATIBLE").lifecycleState("PILOT_ELIGIBLE").build()));
        when(parityService.computeCoverage("jobs", 10L)).thenReturn(new ParityCoverageReport(
                "jobs", 0, 0, 0, 0, 0, 0, 0, 0, 0.0, 0.0, 0L, false,
                List.of("NO_SHADOW_COMPARISONS_RECORDED")));
        when(distributionService.requireVerifiedSnapshotForEnforcement(10L)).thenThrow(new RuntimeException("missing"));

        var preview = modeGovernance.previewTransition("jobs", "hyrrapp-core", "publish", "job_posting", 10L,
                EnforcementMode.CANONICAL_PILOT, "cohort-a");

        assertFalse(preview.permitted());
        assertTrue(preview.blockers().contains("ENFORCEMENT_PARITY_INCOMPLETE"));
        verify(parityService, never()).computeCoverage("jobs");
    }

    @Test
    void companyPilotRejectsIncompleteComparisonsDespiteHighComparability() {
        when(adapterRegistry.findByDomain("jobs")).thenReturn(Optional.of(
                DomainAdapterEntity.builder().id("adapter-jobs").domainId("jobs").adapterVersion("1.0.0")
                        .compatibilityStatus("COMPATIBLE").lifecycleState("PILOT_ELIGIBLE").build()));
        when(parityService.computeCoverage("jobs", 10L)).thenReturn(new ParityCoverageReport(
                "jobs", 10, 10, 9, 0, 0, 0, 1, 0, 90.0, 100.0, 0L, true,
                List.of("INCOMPLETE_COMPARISONS_PRESENT:1")));
        when(distributionService.requireVerifiedSnapshotForEnforcement(10L)).thenThrow(new RuntimeException("missing"));

        var preview = modeGovernance.previewTransition("jobs", "hyrrapp-core", "publish", "job_posting", 10L,
                EnforcementMode.CANONICAL_PILOT, "cohort-a");

        assertFalse(preview.permitted());
        assertTrue(preview.blockers().contains("ENFORCEMENT_PARITY_INCOMPLETE"));
    }

    @Test
    void emergencyRestrictionAndDisabledModeFailClosedSafely() {
        when(adapterRegistry.findByDomain("jobs")).thenReturn(Optional.of(
                DomainAdapterEntity.builder().id("adapter-jobs").domainId("jobs").adapterVersion("1.0.0")
                        .compatibilityStatus("COMPATIBLE").lifecycleState("ACTIVE").build()));
        when(discrepancyService.countUnresolvedSecurityBlockers("jobs", 10L)).thenReturn(0L);
        when(parityService.computeCoverage("jobs", 10L)).thenReturn(new ParityCoverageReport(
                "jobs", 5, 5, 5, 0, 0, 0, 0, 0, 100.0, 100.0, 0L, true, List.of()));
        when(revisionService.incrementRevision(any(), any(), any(), any())).thenReturn(2L);
        when(modeConfigRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        EnforcementModeConfigEntity restricted = modeGovernance.emergencyRestrict(
                "jobs", "hyrrapp-core", "publish", "job_posting", 10L, "Incident containment", "sec-admin");
        assertEquals("RESTRICTED", restricted.getCurrentMode());
        assertTrue(restricted.isEmergencyRestricted());

        restricted.setScopeKey(modeGovernance.buildScopeKey("jobs", "hyrrapp-core", "publish", "job_posting", 10L));
        when(modeConfigRepo.findByScopeKeyIn(anyCollection())).thenReturn(List.of(restricted));
        assertThrows(PolicyEnforcementException.class, () -> pep.enforce(request(ExecutionMode.AUTHORITATIVE, Assurance.MFA), true));
    }

    @Test
    void platformWideRestrictionOverridesTenantSpecificCanonicalMode() {
        String exact = modeGovernance.buildScopeKey("jobs", "hyrrapp-core", "publish", "job_posting", 10L);
        String platformWide = modeGovernance.buildScopeKey("jobs", "*", "*", "*", null);
        when(modeConfigRepo.findByScopeKeyIn(anyCollection())).thenReturn(List.of(
                EnforcementModeConfigEntity.builder().scopeKey(exact).currentMode("CANONICAL_ENFORCED").build(),
                EnforcementModeConfigEntity.builder().scopeKey(platformWide).currentMode("RESTRICTED").build()));

        assertEquals(EnforcementMode.RESTRICTED,
                modeGovernance.resolveEffectiveMode("jobs", "hyrrapp-core", "publish", "job_posting", 10L));
        assertThrows(PolicyEnforcementException.class,
                () -> pep.enforce(request(ExecutionMode.AUTHORITATIVE, Assurance.MFA), true));
        verifyNoInteractions(contextResolver, pdp);
    }

    @Test
    void wildcardModeAppliesToMatchingOperationsAndTenantOverrideWins() {
        String tenantWide = modeGovernance.buildScopeKey("jobs", "hyrrapp-core", "*", "*", 10L);
        String platformExact = modeGovernance.buildScopeKey("jobs", "hyrrapp-core", "publish", "job_posting", null);
        when(modeConfigRepo.findByScopeKeyIn(anyCollection())).thenAnswer(inv -> {
            java.util.Collection<String> keys = inv.getArgument(0);
            List<EnforcementModeConfigEntity> result = new java.util.ArrayList<>();
            if (keys.contains(tenantWide)) result.add(EnforcementModeConfigEntity.builder()
                    .scopeKey(tenantWide).currentMode("LEGACY_WITH_SHADOW").build());
            if (keys.contains(platformExact)) result.add(EnforcementModeConfigEntity.builder()
                    .scopeKey(platformExact).currentMode("CANONICAL_ENFORCED").build());
            return result;
        });

        assertEquals(EnforcementMode.LEGACY_WITH_SHADOW,
                modeGovernance.resolveEffectiveMode("jobs", "hyrrapp-core", "publish", "job_posting", 10L));
        assertEquals(EnforcementMode.CANONICAL_ENFORCED,
                modeGovernance.resolveEffectiveMode("jobs", "hyrrapp-core", "publish", "job_posting", 11L));
    }

    @Test
    void mandatoryStepUpObligationBlocksPasswordAssuranceAndAllowsMfa() {
        when(modeConfigRepo.findByScopeKeyIn(anyCollection())).thenReturn(List.of(
                EnforcementModeConfigEntity.builder().scopeKey(modeGovernance.buildScopeKey(
                        "jobs", "hyrrapp-core", "publish", "job_posting", 10L))
                        .currentMode("CANONICAL_PILOT").build()));
        when(adapterRegistry.findByDomain("jobs")).thenReturn(Optional.of(
                DomainAdapterEntity.builder().id("adapter-jobs").domainId("jobs").adapterVersion("1.0.0")
                        .compatibilityStatus("COMPATIBLE").lifecycleState("PILOT_ELIGIBLE").build()));
        when(adapterRegistry.getSupportedObligations(any())).thenReturn(Set.of("STEP_UP_AUTH", "AUDIT_LOG"));

        TrustedContext passwordCtx = context(Assurance.PASSWORD);
        when(contextResolver.resolve(any(), anyLong())).thenReturn(passwordCtx);
        when(legacyService.evaluateLegacyEquivalent(any(), any(), any())).thenReturn(
                new LegacyDecision(Outcome.ALLOW, "LEGACY_OK", List.of(), List.of(), false, false, "1.0.0"));

        EnforcementDecision decision1 = decision("dec-1", List.of("STEP_UP_AUTH"));
        when(pdp.evaluate(any(), eq(EnforcementMode.CANONICAL_PILOT))).thenReturn(decision1);

        assertThrows(PolicyEnforcementException.class, () -> pep.enforce(request(ExecutionMode.AUTHORITATIVE, Assurance.PASSWORD), true));

        TrustedContext mfaCtx = context(Assurance.MFA);
        when(contextResolver.resolve(any(), anyLong())).thenReturn(mfaCtx);
        EnforcementDecision decision2 = decision("dec-2", List.of("STEP_UP_AUTH", "AUDIT_LOG"));
        when(pdp.evaluate(any(), eq(EnforcementMode.CANONICAL_PILOT))).thenReturn(decision2);

        EnforcementDecision enforced = pep.enforce(request(ExecutionMode.AUTHORITATIVE, Assurance.MFA), true);
        assertEquals(Outcome.ALLOW, enforced.outcome());
        assertEquals(2, enforced.obligationOutcomes().size());
        assertTrue(enforced.obligationOutcomes().stream().allMatch(ObligationOutcome::succeeded));

        // Decision replay must be rejected.
        assertThrows(PolicyEnforcementException.class, () -> pep.assertDecisionNotReplayed(decision2));
    }

    @Test
    void optimisticVersionMismatchBlocksConcurrentModeTransition() {
        when(adapterRegistry.findByDomain("jobs")).thenReturn(Optional.of(
                DomainAdapterEntity.builder().id("adapter-jobs").domainId("jobs").adapterVersion("1.0.0")
                        .compatibilityStatus("COMPATIBLE").lifecycleState("PILOT_ELIGIBLE").build()));
        when(modeConfigRepo.findByScopeKey(anyString())).thenReturn(Optional.of(
                EnforcementModeConfigEntity.builder().id("cfg-1").currentMode("LEGACY_WITH_SHADOW").version(4L).build()));

        assertThrows(PolicyEnforcementException.class, () -> modeGovernance.transitionMode(
                "jobs", "hyrrapp-core", "publish", "job_posting", 10L,
                EnforcementMode.LEGACY_WITH_SHADOW, null, "promote", 2L, "admin"));
    }

    @Test
    void simulationNeverExecutesProductionObligations() {
        EnforcementRequest sim = request(ExecutionMode.SIMULATION, Assurance.PASSWORD);
        List<ObligationOutcome> outcomes = obligationRegistry.enforce(
                List.of("STEP_UP_AUTH", "AUDIT_LOG"), sim, context(Assurance.PASSWORD), Set.of("STEP_UP_AUTH", "AUDIT_LOG"));
        assertTrue(outcomes.stream().noneMatch(ObligationOutcome::executed));
        verifyNoInteractions(auditService);
    }

    private TrustedContext context(Assurance assurance) {
        return new TrustedContext(
                new PrincipalContext(7L, 7L, null, "sess-1", assurance, true, true, Set.of("CORE_SYSTEM:USER")),
                new TenantContext(10L, 10L, null, "COMPANY_ADMIN", true, true, true),
                new ResourceContext("job_posting", "100", 10L, 7L, 1L, "ACTIVE", Set.of(), Map.of(), Set.of()),
                Set.of("COMPANY:COMPANY_ADMIN"), Set.of("jobs.posting.publish"), Set.of(),
                true, false, true, new SecurityRevisions(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1),
                true, List.of(), Instant.now());
    }

    private EnforcementDecision decision(String id, List<String> obligations) {
        return new EnforcementDecision(
                id, Outcome.ALLOW, Completeness.COMPLETE, "rel-1", 1L, "2.0.0", "adapter-jobs", "1.0.0",
                new SecurityRevisions(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1), 1L, List.of(), obligations, List.of(),
                Instant.now(), Instant.now().plusSeconds(60), "POLICY_PERMITTED", "audit:1", "corr-1",
                ExecutionMode.AUTHORITATIVE, EnforcementMode.CANONICAL_PILOT, CanonicalEnforcementModels.CONTRACT_VERSION);
    }

    private EnforcementRequest request(ExecutionMode mode, Assurance assurance) {
        return new EnforcementRequest(
                "req-1", "corr-1", 7L, 7L, null, "sess-1", assurance, 10L, 10L, null,
                "jobs", "ep:jobs:http:publish", "job_posting", "100", 1L, "publish",
                "jobs.posting.publish", Map.of(), 1L, null, mode,
                CanonicalEnforcementModels.CONTRACT_VERSION, "OPERATIONAL", false, true, true);
    }
}

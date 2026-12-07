package com.hyrrapp.common.policy.enforcement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.contextauth.ContextualAuthorizationModels.Assurance;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.policy.PolicyEvaluationEngine.Completeness;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;
import com.hyrrapp.common.policy.enforcement.entity.DecisionComparisonEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementDiscrepancyEntity;
import com.hyrrapp.common.policy.enforcement.legacy.LegacyCompatibilityService;
import com.hyrrapp.common.policy.enforcement.legacy.LegacyCompatibilityService.LegacyDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.*;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService;
import com.hyrrapp.common.policy.enforcement.parity.EnforcementDiscrepancyService;
import com.hyrrapp.common.policy.enforcement.repository.DecisionComparisonRepository;
import com.hyrrapp.common.policy.enforcement.repository.DiscrepancyAuditRepository;
import com.hyrrapp.common.policy.enforcement.repository.EnforcementDiscrepancyRepository;
import com.hyrrapp.common.policy.enforcement.repository.ShadowEvaluationRepository;
import com.hyrrapp.common.policy.simulation.PolicySimulationSpringService;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShadowParityAndDiscrepancyGovernanceTest {

    @Mock private RoleRegistryService roleRegistry;
    @Mock private ShadowEvaluationRepository shadowRepo;
    @Mock private DecisionComparisonRepository compRepo;
    @Mock private EnforcementDiscrepancyRepository discRepo;
    @Mock private DiscrepancyAuditRepository discAuditRepo;
    @Mock private ProcessingOutboxEventRepository outboxRepo;
    @Mock private PolicySimulationSpringService simulationService;

    private LegacyCompatibilityService legacyService;
    private EnforcementDiscrepancyService discrepancyService;
    private DecisionParityService parityService;

    @BeforeEach
    void setUp() {
        legacyService = new LegacyCompatibilityService(roleRegistry);
        ObjectMapper mapper = new ObjectMapper();
        discrepancyService = new EnforcementDiscrepancyService(discRepo, discAuditRepo, outboxRepo, mapper);
        parityService = new DecisionParityService(shadowRepo, compRepo, discrepancyService, simulationService, mapper);
    }

    @Test
    void insecureLegacyAllowViolatingTenantMembershipIsClassifiedAsSecurityDefect() {
        when(roleRegistry.definitions()).thenReturn(List.of(
                new RoleRegistryDtos.RoleDefinition("COMPANY:RECRUITER", "RECRUITER", "COMPANY",
                        "RECRUITMENT", "TENANT", "HUMAN", "IMPLEMENTED_UNVERIFIED", "CompanyRole.java")));

        TrustedContext nonMemberContext = new TrustedContext(
                new PrincipalContext(7L, 7L, null, "sess-1", Assurance.PASSWORD, true, true, Set.of()),
                new TenantContext(10L, 10L, null, null, false, true, true),
                new ResourceContext("job_posting", "100", 10L, null, 1L, "ACTIVE", Set.of(), Map.of(), Set.of()),
                Set.of("COMPANY:RECRUITER"), Set.of(), Set.of(),
                true, false, true, new SecurityRevisions(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1),
                true, List.of(), Instant.now());

        EnforcementRequest req = new EnforcementRequest(
                "req-1", "corr-1", 7L, 7L, null, "sess-1", Assurance.PASSWORD, 10L, 10L, null,
                "jobs", "ep:jobs:http:publish", "job_posting", "100", 1L, "publish",
                "jobs.posting.publish", Map.of(), 1L, null, ExecutionMode.SHADOW,
                CanonicalEnforcementModels.CONTRACT_VERSION, "OPERATIONAL", false, false, true);

        LegacyDecision legacy = legacyService.evaluateLegacyEquivalent(req, nonMemberContext, true);
        assertTrue(legacy.securityDefectDetected());
        assertEquals("LEGACY_ALLOW_VIOLATES_MANDATORY_SECURITY", legacy.reasonCode());

        when(compRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(discRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        EnforcementDecision canonicalDeny = new EnforcementDecision(
                "dec-1", Outcome.DENY, Completeness.COMPLETE, "rel-1", 1L, "2.0.0", "adapter-jobs", "1.0.0",
                nonMemberContext.revisions(), 1L, List.of(), List.of(), List.of(),
                Instant.now(), Instant.now(), "TENANT_MEMBERSHIP_NOT_ACTIVE", "audit:1", "corr-1",
                ExecutionMode.SHADOW, EnforcementMode.LEGACY_WITH_SHADOW, CanonicalEnforcementModels.CONTRACT_VERSION);

        DecisionComparisonEntity comp = parityService.recordShadowAndCompare(req, nonMemberContext, legacy, canonicalDeny, false);
        assertEquals("ACCESS_REDUCTION", comp.getClassification());
        verify(discRepo).save(argThat(d -> "LEGACY_SECURITY_DEFECT".equals(d.getClassification())
                && "CRITICAL".equals(d.getSeverity())));
    }

    @Test
    void mandatorySecurityDiscrepancyCannotBeWaivedAsIntentionalDifference() {
        EnforcementDiscrepancyEntity critical = EnforcementDiscrepancyEntity.builder()
                .id("disc-1")
                .domainId("jobs")
                .classification("UNAUTHORIZED_CROSS_TENANT_ACCESS")
                .severity("CRITICAL")
                .lifecycleState("DETECTED")
                .build();
        when(discRepo.findById("disc-1")).thenReturn(Optional.of(critical));

        assertThrows(PolicyEnforcementException.class, () ->
                discrepancyService.approveIntentionalDifference("disc-1", "Trying to waive tenant bypass", "admin"));
    }

    @Test
    void recurrenceReopensPreviouslyVerifiedDiscrepancy() {
        EnforcementDiscrepancyEntity verified = EnforcementDiscrepancyEntity.builder()
                .id("disc-2")
                .dedupKey("jobs|adapter-jobs|ep:1|LEGITIMATE_ACCESS_REDUCTION|10")
                .domainId("jobs")
                .adapterId("adapter-jobs")
                .enforcementPointId("ep:1")
                .classification("LEGITIMATE_ACCESS_REDUCTION")
                .severity("MEDIUM")
                .lifecycleState("VERIFIED")
                .occurrenceCount(1L)
                .build();
        when(discRepo.findByDedupKey(anyString())).thenReturn(Optional.of(verified));
        when(discRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        EnforcementDiscrepancyEntity updated = discrepancyService.recordOrDeduplicate(
                10L, "jobs", "adapter-jobs", "ep:1", "LEGITIMATE_ACCESS_REDUCTION",
                DiscrepancySeverity.MEDIUM, "ALLOW", "DENY", List.of("OBLIGATION"), "rel-2", 5L, "PARITY_ENGINE");
        assertEquals("REOPENED", updated.getLifecycleState());
        assertEquals(2L, updated.getOccurrenceCount());
    }

    @Test
    void companyParityOverviewUsesOnlyCompanyEvidenceAndBlockers() {
        DecisionComparisonEntity companyComparison = DecisionComparisonEntity.builder()
                .companyId(10L).domainId("jobs").classification("EXACT_MATCH").build();
        when(compRepo.findByDomainIdAndCompanyIdOrderByComparedAtDescIdDesc("jobs", 10L))
                .thenReturn(List.of(companyComparison));
        when(shadowRepo.countByDomainIdAndCompanyId("jobs", 10L)).thenReturn(1L);
        when(discRepo.countByDomainIdAndCompanyIdAndSeverityAndLifecycleStateNotIn(eq("jobs"), eq(10L), anyString(), anyList()))
                .thenReturn(0L);

        var report = parityService.computeCoverage("jobs", 10L);

        assertEquals(1L, report.totalComparisons());
        assertEquals(1L, report.totalShadowEvaluations());
        assertEquals(100.0, report.exactParityPct());
        verify(compRepo, never()).findByDomainIdOrderByComparedAtDescIdDesc("jobs");
        verify(shadowRepo, never()).countByDomainId("jobs");
    }

    @Test
    void domainDiscrepancyListDoesNotIgnoreCompanyScope() {
        discrepancyService.listDiscrepancies("jobs", 10L);
        verify(discRepo).findByDomainIdAndCompanyIdOrderByUpdatedAtDescIdDesc("jobs", 10L);
        verify(discRepo, never()).findByDomainIdOrderByUpdatedAtDescIdDesc("jobs");
    }

    @Test
    void companyWideOverviewCountsOnlyCompanySecurityBlockers() {
        when(compRepo.findByCompanyIdOrderByComparedAtDescIdDesc(10L)).thenReturn(List.of());
        when(discRepo.countByCompanyIdAndSeverityAndLifecycleStateNotIn(eq(10L), anyString(), anyList()))
                .thenReturn(1L);

        var report = parityService.computeCoverage(null, 10L);

        assertEquals(2L, report.unresolvedSecurityBlockers());
        verify(discRepo, never()).countBySeverityAndLifecycleStateNotIn(anyString(), anyList());
    }

    @Test
    void verificationWithoutRealEvidenceIsRejected() {
        EnforcementDiscrepancyEntity detected = EnforcementDiscrepancyEntity.builder()
                .id("disc-3").domainId("jobs").lifecycleState("DETECTED").build();
        when(discRepo.findById("disc-3")).thenReturn(Optional.of(detected));

        assertThrows(PolicyEnforcementException.class, () ->
                discrepancyService.updateRemediation("disc-3", DiscrepancyLifecycleState.VERIFIED, "  ", "admin"));
        verify(discRepo, never()).save(any());
    }
}

package com.hyrrapp.common.acceptance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.acceptance.dto.*;
import com.hyrrapp.common.acceptance.entity.SupportAcceptanceAuditEntity;
import com.hyrrapp.common.acceptance.entity.SupportAcceptanceCampaignEntity;
import com.hyrrapp.common.acceptance.entity.SupportAcceptanceDefectEntity;
import com.hyrrapp.common.acceptance.entity.SupportAcceptanceExecutionEntity;
import com.hyrrapp.common.acceptance.repository.SupportAcceptanceAuditRepository;
import com.hyrrapp.common.acceptance.repository.SupportAcceptanceCampaignRepository;
import com.hyrrapp.common.acceptance.repository.SupportAcceptanceDefectRepository;
import com.hyrrapp.common.acceptance.repository.SupportAcceptanceExecutionRepository;
import com.hyrrapp.common.acceptance.service.SupportAcceptanceTestingServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module118AcceptanceTestingTest {

    @Mock
    private SupportAcceptanceCampaignRepository campaignRepository;

    @Mock
    private SupportAcceptanceExecutionRepository executionRepository;

    @Mock
    private SupportAcceptanceDefectRepository defectRepository;

    @Mock
    private SupportAcceptanceAuditRepository auditRepository;

    private SupportAcceptanceTestingServiceImpl acceptanceService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal srePrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal customerPrincipal;

    @BeforeEach
    void setUp() {
        acceptanceService = new SupportAcceptanceTestingServiceImpl(
                campaignRepository,
                executionRepository,
                defectRepository,
                auditRepository,
                objectMapper
        );

        securityEvaluator = new SupportSecurityEvaluator(null);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        srePrincipal = UserPrincipal.builder()
                .id(2L)
                .email("sre@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SRE")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        customerPrincipal = UserPrincipal.builder()
                .id(4L)
                .email("customer@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                .build();
    }

    @Test
    @DisplayName("Test 1: Architecture Catalog Loading — 7 Domains and 8 Invariants (INV-ACC-01 to INV-ACC-08)")
    void testArchitectureCatalogLoading_SevenDomainsAndEightInvariants() {
        AcceptanceCatalogDto catalog = acceptanceService.getCatalog();
        assertNotNull(catalog);
        assertEquals("MODULE_118_SECURITY_PERFORMANCE_RELIABILITY_RECOVERY_ACCEPTANCE_TESTING", catalog.getModule());
        assertEquals("PHASE_24_FINAL_VERIFICATION_AND_PRODUCTION_READINESS", catalog.getPhase());

        assertNotNull(catalog.getDomains());
        assertEquals(7, catalog.getDomains().size());

        List<String> domainKeys = catalog.getDomains().stream()
                .map(AcceptanceCatalogDto.DomainDto::getDomainKey)
                .toList();
        assertTrue(domainKeys.contains("SECURITY_ACCEPTANCE_TESTING"));
        assertTrue(domainKeys.contains("PERFORMANCE_ACCEPTANCE_TESTING"));
        assertTrue(domainKeys.contains("RELIABILITY_AND_CONCURRENCY_TESTING"));
        assertTrue(domainKeys.contains("FAILURE_RECOVERY_ACCEPTANCE_TESTING"));
        assertTrue(domainKeys.contains("OBSERVABILITY_AND_FAILURE_DIAGNOSTICS"));
        assertTrue(domainKeys.contains("CI_CD_AUTOMATED_RELEASE_GATES"));
        assertTrue(domainKeys.contains("SRE_ACCEPTANCE_TESTING_CONSOLE"));

        assertNotNull(catalog.getInvariants());
        assertEquals(8, catalog.getInvariants().size());
        List<String> invIds = catalog.getInvariants().stream()
                .map(AcceptanceCatalogDto.InvariantDto::getId)
                .toList();
        for (int i = 1; i <= 8; i++) {
            assertTrue(invIds.contains("INV-ACC-0" + i));
        }
    }

    @Test
    @DisplayName("Test 2: Trigger Acceptance Campaign — All Dimensions Successful Execution")
    void testTriggerAcceptanceCampaign_AllDimensions_SuccessfulVerdict() {
        TriggerAcceptanceCampaignRequest request = TriggerAcceptanceCampaignRequest.builder()
                .campaignName("Full Monolith Pre-Release Acceptance")
                .targetDimension("ALL_DIMENSIONS")
                .simulateDefect(false)
                .environment("STAGING")
                .build();

        AcceptanceCampaignDto campaign = acceptanceService.triggerAcceptanceCampaign(request, "lead-qa");

        assertNotNull(campaign);
        assertNotNull(campaign.getCampaignId());
        assertTrue(campaign.getCampaignId().startsWith("CAMP-ACC-"));
        assertEquals("PASS", campaign.getVerdict());
        assertEquals(8, campaign.getTotalTests());
        assertEquals(8, campaign.getPassedTests());
        assertEquals(0, campaign.getFailedTests());
        assertNotNull(campaign.getExecutions());
        assertEquals(8, campaign.getExecutions().size());

        verify(campaignRepository, times(1)).save(any(SupportAcceptanceCampaignEntity.class));
        verify(executionRepository, times(1)).saveAll(any());
        verify(auditRepository, atLeast(2)).save(any(SupportAcceptanceAuditEntity.class));
    }

    @Test
    @DisplayName("Test 3: Zero-Vulnerability Release Gate — Defect Injection Blocks Acceptance (INV-ACC-01)")
    void testTriggerAcceptanceCampaign_SimulatedDefect_BlocksProductionGate() {
        TriggerAcceptanceCampaignRequest request = TriggerAcceptanceCampaignRequest.builder()
                .campaignName("Fault Injected Acceptance Campaign")
                .targetDimension("SECURITY")
                .simulateDefect(true)
                .environment("STAGING")
                .build();

        AcceptanceCampaignDto campaign = acceptanceService.triggerAcceptanceCampaign(request, "qa-tester");

        assertNotNull(campaign);
        assertEquals("FAIL", campaign.getVerdict());
        assertEquals(1, campaign.getFailedTests());

        // Verify defect entity was saved
        verify(defectRepository, times(1)).save(any(SupportAcceptanceDefectEntity.class));

        // When open defects exist, dashboard summary reports BLOCKED
        when(defectRepository.countByStatus("OPEN")).thenReturn(1L);
        when(defectRepository.countByStatus("RESOLVED")).thenReturn(0L);

        AcceptanceSummaryDto summary = acceptanceService.getDashboardSummary();
        assertEquals("BLOCKED", summary.getProductionReadinessVerdict());
        assertEquals(1L, summary.getOpenDefects());
    }

    @Test
    @DisplayName("Test 4: Security Acceptance — Anti-IDOR & Tenant Isolation Boundary (INV-ACC-02)")
    void testSecurityAcceptance_AntiIdorAndTenantIsolation() {
        TriggerAcceptanceCampaignRequest request = TriggerAcceptanceCampaignRequest.builder()
                .targetDimension("SECURITY")
                .simulateDefect(false)
                .build();

        AcceptanceCampaignDto campaign = acceptanceService.triggerAcceptanceCampaign(request, "sec-eng");
        assertNotNull(campaign);

        AcceptanceExecutionDto execution = campaign.getExecutions().get(0);
        assertEquals("SECURITY", execution.getDimension());
        assertEquals("PASS", execution.getVerdict());
        assertTrue(execution.getMeasuredMetric().contains("HTTP 403 Forbidden"));
        assertEquals("INV-ACC-02", execution.getInvariantId());
    }

    @Test
    @DisplayName("Test 5: Performance Acceptance — Empirical Benchmarks & Latency Budget (INV-ACC-03)")
    void testPerformanceAcceptance_OLTPAndCompositeBenchmarks() {
        AcceptanceBenchmarkResultDto result = acceptanceService.runBenchmark(
                "OLTP_TICKET_LOOKUP", 50, 250.0);

        assertNotNull(result);
        assertEquals("OLTP_TICKET_LOOKUP", result.getWorkflow());
        assertEquals(50, result.getConcurrencyLevel());
        assertTrue(result.getP95Ms() <= 250.0);
        assertTrue(result.getWithinBudget());
        assertEquals(0.0, result.getErrorRate());
        assertTrue(result.getNotes().contains("PASSED"));
    }

    @Test
    @DisplayName("Test 6: Reliability Acceptance — Idempotency & Duplicate Request Suppression (INV-ACC-04)")
    void testReliabilityAcceptance_IdempotencyAndAntiDuplicateExecution() {
        TriggerAcceptanceCampaignRequest request = TriggerAcceptanceCampaignRequest.builder()
                .targetDimension("RELIABILITY")
                .simulateDefect(false)
                .build();

        AcceptanceCampaignDto campaign = acceptanceService.triggerAcceptanceCampaign(request, "sre-reliability");
        assertNotNull(campaign);

        AcceptanceExecutionDto execution = campaign.getExecutions().get(0);
        assertEquals("RELIABILITY", execution.getDimension());
        assertEquals("PASS", execution.getVerdict());
        assertTrue(execution.getMeasuredMetric().contains("0 duplicate transitions"));
        assertEquals("INV-ACC-04", execution.getInvariantId());
    }

    @Test
    @DisplayName("Test 7: Reliability Acceptance — Graceful Degradation on Non-Critical Failure (INV-ACC-05)")
    void testReliabilityAcceptance_GracefulDegradationOnNotificationFailover() {
        TriggerAcceptanceCampaignRequest request = TriggerAcceptanceCampaignRequest.builder()
                .targetDimension("RELIABILITY")
                .simulateDefect(false)
                .build();

        AcceptanceCampaignDto campaign = acceptanceService.triggerAcceptanceCampaign(request, "sre-reliability");
        assertNotNull(campaign);

        AcceptanceExecutionDto execution = campaign.getExecutions().get(1);
        assertEquals("RELIABILITY", execution.getDimension());
        assertEquals("PASS", execution.getVerdict());
        assertTrue(execution.getMeasuredMetric().contains("Circuit state=OPEN"));
        assertEquals("INV-ACC-05", execution.getInvariantId());
    }

    @Test
    @DisplayName("Test 8: Failure Recovery Acceptance — Process Restart RTO & DB Checksum Match (INV-ACC-06)")
    void testFailureRecoveryAcceptance_ProcessRestartAndDbRestore() {
        TriggerAcceptanceCampaignRequest request = TriggerAcceptanceCampaignRequest.builder()
                .targetDimension("FAILURE_RECOVERY")
                .simulateDefect(false)
                .build();

        AcceptanceCampaignDto campaign = acceptanceService.triggerAcceptanceCampaign(request, "sre-dr");
        assertNotNull(campaign);
        assertEquals(2, campaign.getExecutions().size());

        AcceptanceExecutionDto restartExec = campaign.getExecutions().get(0);
        assertEquals("FAILURE_RECOVERY", restartExec.getDimension());
        assertTrue(restartExec.getMeasuredMetric().contains("RTO=3.8s"));
        assertEquals("INV-ACC-06", restartExec.getInvariantId());

        AcceptanceExecutionDto restoreExec = campaign.getExecutions().get(1);
        assertEquals("FAILURE_RECOVERY", restoreExec.getDimension());
        assertTrue(restoreExec.getMeasuredMetric().contains("Checksum match=100%"));
        assertEquals("INV-ACC-06", restoreExec.getInvariantId());
    }

    @Test
    @DisplayName("Test 9: SupportSecurityEvaluator — Auditor Zero-Mutation Guard (INV-ACC-07)")
    void testSecurityEvaluator_AuditorZeroMutationGuard() {
        // Auditor principal can view dashboard
        assertTrue(securityEvaluator.canViewAcceptanceDashboard(auditorPrincipal));

        // Auditor principal cannot execute acceptance tests (Zero-Mutation Guard)
        assertFalse(securityEvaluator.canExecuteAcceptanceTesting(auditorPrincipal));

        // Auditor principal cannot manage campaigns
        assertFalse(securityEvaluator.canManageAcceptanceCampaigns(auditorPrincipal));

        // Customer principal cannot view or execute
        assertFalse(securityEvaluator.canViewAcceptanceDashboard(customerPrincipal));
        assertFalse(securityEvaluator.canExecuteAcceptanceTesting(customerPrincipal));
    }

    @Test
    @DisplayName("Test 10: SupportSecurityEvaluator — Admin & SRE Permissions")
    void testSecurityEvaluator_AdminAndSrePermissions() {
        // Super Admin
        assertTrue(securityEvaluator.canViewAcceptanceDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canExecuteAcceptanceTesting(adminPrincipal));
        assertTrue(securityEvaluator.canManageAcceptanceCampaigns(adminPrincipal));

        // SRE
        assertTrue(securityEvaluator.canViewAcceptanceDashboard(srePrincipal));
        assertTrue(securityEvaluator.canExecuteAcceptanceTesting(srePrincipal));
        assertTrue(securityEvaluator.canManageAcceptanceCampaigns(srePrincipal));
    }
}


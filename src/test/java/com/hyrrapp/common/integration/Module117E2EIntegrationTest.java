package com.hyrrapp.common.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.integration.dto.*;
import com.hyrrapp.common.integration.entity.SupportIntegrationTestAuditEntity;
import com.hyrrapp.common.integration.entity.SupportIntegrationTestScenarioEntity;
import com.hyrrapp.common.integration.entity.SupportIntegrationTestSuiteEntity;
import com.hyrrapp.common.integration.repository.SupportIntegrationTestAuditRepository;
import com.hyrrapp.common.integration.repository.SupportIntegrationTestScenarioRepository;
import com.hyrrapp.common.integration.repository.SupportIntegrationTestSuiteRepository;
import com.hyrrapp.common.integration.service.SupportE2EIntegrationTestingServiceImpl;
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
class Module117E2EIntegrationTest {

    @Mock
    private SupportIntegrationTestSuiteRepository suiteRepository;

    @Mock
    private SupportIntegrationTestScenarioRepository scenarioRepository;

    @Mock
    private SupportIntegrationTestAuditRepository auditRepository;

    private SupportE2EIntegrationTestingServiceImpl integrationService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal srePrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal customerPrincipal;

    @BeforeEach
    void setUp() {
        integrationService = new SupportE2EIntegrationTestingServiceImpl(
                suiteRepository,
                scenarioRepository,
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
    @DisplayName("Test 1: Architecture Catalog Loading — 7 Domains and 8 Invariants (INV-INT-01 to INV-INT-08)")
    void testArchitectureCatalogLoading_SevenDomainsAndEightInvariants() {
        IntegrationCatalogDto catalog = integrationService.getCatalog();
        assertNotNull(catalog);
        assertEquals("MODULE_117_END_TO_END_API_UI_DATABASE_INTERSERVICE_INTEGRATION_TESTING", catalog.getModule());
        assertEquals("PHASE_24_FINAL_VERIFICATION_AND_PRODUCTION_READINESS", catalog.getPhase());

        assertNotNull(catalog.getDomains());
        assertEquals(7, catalog.getDomains().size());

        List<String> domainKeys = catalog.getDomains().stream()
                .map(IntegrationCatalogDto.DomainDto::getDomainKey)
                .toList();
        assertTrue(domainKeys.contains("BACKEND_API_INTEGRATION_TESTING"));
        assertTrue(domainKeys.contains("POSTGRESQL_AND_PERSISTENCE_INTEGRATION"));
        assertTrue(domainKeys.contains("FRONTEND_TO_BACKEND_UI_INTEGRATION"));
        assertTrue(domainKeys.contains("AUTHENTICATION_AND_AUTHORIZATION_INTEGRATION"));
        assertTrue(domainKeys.contains("CROSS_MODULE_BUSINESS_INTEGRATION"));
        assertTrue(domainKeys.contains("EXTERNAL_AND_ASYNCHRONOUS_INTEGRATION"));
        assertTrue(domainKeys.contains("SRE_E2E_INTEGRATION_TESTING_CONSOLE"));

        assertNotNull(catalog.getInvariants());
        assertEquals(8, catalog.getInvariants().size());
        List<String> invIds = catalog.getInvariants().stream()
                .map(IntegrationCatalogDto.InvariantDto::getId)
                .toList();
        for (int i = 1; i <= 8; i++) {
            assertTrue(invIds.contains("INV-INT-0" + i));
        }
    }

    @Test
    @DisplayName("Test 2: Trigger Integration Suite — All Boundaries Successful Execution")
    void testTriggerIntegrationSuite_AllBoundaries_SuccessfulExecution() {
        TriggerIntegrationSuiteRequest request = TriggerIntegrationSuiteRequest.builder()
                .suiteName("Full Monolith Boundary Integration Run")
                .targetBoundary("ALL_BOUNDARIES")
                .simulateFailure(false)
                .environment("STAGING")
                .build();

        IntegrationTestSuiteDto suite = integrationService.triggerIntegrationSuite(request, "sre-lead");

        assertNotNull(suite);
        assertNotNull(suite.getSuiteId());
        assertTrue(suite.getSuiteId().startsWith("SUITE-INT-"));
        assertEquals("PASSED", suite.getStatus());
        assertEquals(6, suite.getTotalScenarios());
        assertEquals(6, suite.getPassedScenarios());
        assertEquals(0, suite.getFailedScenarios());
        assertNotNull(suite.getScenarios());
        assertEquals(6, suite.getScenarios().size());

        verify(suiteRepository, times(1)).save(any(SupportIntegrationTestSuiteEntity.class));
        verify(scenarioRepository, times(1)).saveAll(any());
        verify(auditRepository, atLeast(2)).save(any(SupportIntegrationTestAuditEntity.class));
    }

    @Test
    @DisplayName("Test 3: Trigger Integration Suite — Simulated Failure & Rollback Integrity (INV-INT-01)")
    void testTriggerIntegrationSuite_SimulatedFailure_TransactionRollbackFault() {
        TriggerIntegrationSuiteRequest request = TriggerIntegrationSuiteRequest.builder()
                .suiteName("Fault Injection Integration Run")
                .targetBoundary("POSTGRESQL_AND_PERSISTENCE_INTEGRATION")
                .simulateFailure(true)
                .environment("STAGING")
                .build();

        IntegrationTestSuiteDto suite = integrationService.triggerIntegrationSuite(request, "sre-tester");

        assertNotNull(suite);
        assertEquals("FAILED", suite.getStatus());
        assertEquals(1, suite.getFailedScenarios());

        IntegrationTestScenarioDto failedScenario = suite.getScenarios().get(0);
        assertEquals("FAILED", failedScenario.getStatus());
        assertTrue(failedScenario.getAssertionsFailed() > 0);
        assertTrue(failedScenario.getDetails().contains("Simulated failure injection"));
    }

    @Test
    @DisplayName("Test 4: Standalone Boundary Assertion — Healthy vs Injected Failure Execution")
    void testSingleBoundaryAssertion_SuccessAndFailure() {
        IntegrationAssertionResultDto passResult = integrationService.executeBoundaryAssertion(
                "BACKEND_API_INTEGRATION_TESTING", false);
        assertNotNull(passResult);
        assertTrue(passResult.isPassed());
        assertTrue(passResult.getMessage().contains("PASSED"));

        IntegrationAssertionResultDto failResult = integrationService.executeBoundaryAssertion(
                "POSTGRESQL_AND_PERSISTENCE_INTEGRATION", true);
        assertNotNull(failResult);
        assertFalse(failResult.isPassed());
        assertTrue(failResult.getMessage().contains("FAILED"));
    }

    @Test
    @DisplayName("Test 5: Dashboard Summary Aggregation & Monolith Health Calculation")
    void testDashboardSummaryAggregation_HealthyAndDegraded() {
        when(suiteRepository.count()).thenReturn(3L);
        when(suiteRepository.countByStatus("PASSED")).thenReturn(3L);
        when(suiteRepository.countByStatus("FAILED")).thenReturn(0L);

        SupportIntegrationTestSuiteEntity entity = SupportIntegrationTestSuiteEntity.builder()
                .suiteId("SUITE-INT-01")
                .suiteName("Nightly Run")
                .targetBoundary("ALL_BOUNDARIES")
                .status("PASSED")
                .totalScenarios(6)
                .passedScenarios(6)
                .failedScenarios(0)
                .durationMs(1200L)
                .startedAt(OffsetDateTime.now())
                .completedAt(OffsetDateTime.now())
                .executedBy("ci-bot")
                .build();

        when(suiteRepository.findAllByOrderByStartedAtDesc()).thenReturn(List.of(entity));

        IntegrationSummaryDto summary = integrationService.getDashboardSummary();
        assertNotNull(summary);
        assertEquals(3L, summary.getTotalSuites());
        assertEquals(3L, summary.getPassedSuites());
        assertEquals(0L, summary.getFailedSuites());
        assertEquals(100.0, summary.getOverallPassRate());
        assertEquals("HEALTHY", summary.getMonolithIntegrityStatus());
        assertNotNull(summary.getBoundaryCoverage());
        assertEquals(6, summary.getBoundaryCoverage().size());
    }

    @Test
    @DisplayName("Test 6: Anti-IDOR & Tenant Boundary Integrity Assertion (INV-INT-02)")
    void testAntiIdorAndTenantBoundaryEnforcement_ScenarioValidation() {
        TriggerIntegrationSuiteRequest request = TriggerIntegrationSuiteRequest.builder()
                .targetBoundary("AUTHENTICATION_AND_AUTHORIZATION_INTEGRATION")
                .simulateFailure(false)
                .build();

        IntegrationTestSuiteDto suite = integrationService.triggerIntegrationSuite(request, "sec-tester");
        assertNotNull(suite);
        assertEquals(1, suite.getScenarios().size());

        IntegrationTestScenarioDto scenario = suite.getScenarios().get(0);
        assertEquals("AUTHENTICATION_AND_AUTHORIZATION_INTEGRATION", scenario.getIntegrationBoundary());
        assertEquals("PASSED", scenario.getStatus());
        assertTrue(scenario.getExpectedOutcome().contains("HTTP 403"));
        assertTrue(scenario.getDetails().contains("INV-INT-02"));
    }

    @Test
    @DisplayName("Test 7: Frontend-to-Backend State Synchronization (INV-INT-04)")
    void testFrontendBackendStateSynchronization_ScenarioValidation() {
        TriggerIntegrationSuiteRequest request = TriggerIntegrationSuiteRequest.builder()
                .targetBoundary("FRONTEND_TO_BACKEND_UI_INTEGRATION")
                .simulateFailure(false)
                .build();

        IntegrationTestSuiteDto suite = integrationService.triggerIntegrationSuite(request, "qa-tester");
        assertNotNull(suite);
        assertEquals(1, suite.getScenarios().size());

        IntegrationTestScenarioDto scenario = suite.getScenarios().get(0);
        assertEquals("FRONTEND_TO_BACKEND_UI_INTEGRATION", scenario.getIntegrationBoundary());
        assertEquals("PASSED", scenario.getStatus());
        assertTrue(scenario.getActualOutcome().contains("zero UI drift"));
        assertTrue(scenario.getDetails().contains("INV-INT-04"));
    }

    @Test
    @DisplayName("Test 8: Cross-Module Event Lineage & Async Test Double Sandboxing (INV-INT-05, INV-INT-06)")
    void testCrossModuleEventAndAsyncSandboxContainment_ScenarioValidation() {
        TriggerIntegrationSuiteRequest request = TriggerIntegrationSuiteRequest.builder()
                .targetBoundary("EXTERNAL_AND_ASYNCHRONOUS_INTEGRATION")
                .simulateFailure(false)
                .build();

        IntegrationTestSuiteDto suite = integrationService.triggerIntegrationSuite(request, "platform-eng");
        assertNotNull(suite);

        IntegrationTestScenarioDto scenario = suite.getScenarios().get(0);
        assertEquals("EXTERNAL_AND_ASYNCHRONOUS_INTEGRATION", scenario.getIntegrationBoundary());
        assertEquals("PASSED", scenario.getStatus());
        assertTrue(scenario.getExpectedOutcome().contains("zero live external network calls"));
        assertTrue(scenario.getDetails().contains("INV-INT-06"));
    }

    @Test
    @DisplayName("Test 9: SupportSecurityEvaluator — Auditor Zero-Mutation Guard (INV-INT-07)")
    void testSecurityEvaluator_AuditorZeroMutationGuard() {
        // Auditor principal can view dashboard
        assertTrue(securityEvaluator.canViewIntegrationDashboard(auditorPrincipal));

        // Auditor principal cannot execute integration tests (Zero-Mutation Guard)
        assertFalse(securityEvaluator.canExecuteIntegrationTests(auditorPrincipal));

        // Auditor principal cannot manage integration suites
        assertFalse(securityEvaluator.canManageIntegrationSuites(auditorPrincipal));

        // Customer principal cannot view or execute
        assertFalse(securityEvaluator.canViewIntegrationDashboard(customerPrincipal));
        assertFalse(securityEvaluator.canExecuteIntegrationTests(customerPrincipal));
    }

    @Test
    @DisplayName("Test 10: SupportSecurityEvaluator — Admin & SRE Permissions")
    void testSecurityEvaluator_AdminAndSrePermissions() {
        // Super Admin
        assertTrue(securityEvaluator.canViewIntegrationDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canExecuteIntegrationTests(adminPrincipal));
        assertTrue(securityEvaluator.canManageIntegrationSuites(adminPrincipal));

        // SRE
        assertTrue(securityEvaluator.canViewIntegrationDashboard(srePrincipal));
        assertTrue(securityEvaluator.canExecuteIntegrationTests(srePrincipal));
        assertTrue(securityEvaluator.canManageIntegrationSuites(srePrincipal));
    }
}

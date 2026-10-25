package com.hyrrapp.common.cutover;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 57 — Production Cutover, Rollback & Monolith Decommissioning Tests")
class Module57ProductionCutoverAndRollbackTest {

    private CutoverGovernanceEngine governanceEngine;
    private TrafficRoutingManager routingManager;

    @BeforeEach
    void setUp() {
        governanceEngine = new CutoverGovernanceEngine();
        routingManager = new TrafficRoutingManager();
    }

    @Test
    @DisplayName("Gate Invariant: Reject cutover when service-owned data boundary is unresolved")
    void testGateRejectsUnresolvedDataOwnership() {
        ServiceCutoverAssessment assessment = new ServiceCutoverAssessment(
                "hyrrapp-identity-service",
                "Authentication and JWT issuance",
                "services/hyrrapp-identity-service",
                "/api/v1/auth"
        );
        assessment.setIndependentBuildVerified(true);
        assessment.setIndependentStartupVerified(true);
        assessment.setRuntimeConfigurationValid(true);
        assessment.setSecurityParityVerified(true);
        assessment.setTenantIsolationVerified(true);
        assessment.setApiCompatibilityVerified(true);
        // Data ownership NOT verified (still shares database tables with monolith)
        assessment.setServiceOwnedDataVerified(false);
        assessment.setDatabaseMigrationSafe(true);
        assessment.setRollbackPlanTested(true);
        assessment.setPerformanceAccepted(true);
        assessment.setObservabilityConfigured(true);
        assessment.setDisasterRecoveryVerified(true);
        assessment.setHumanCutoverApproved(true);

        CutoverGateVerdict verdict = governanceEngine.evaluateGate(assessment);

        assertEquals(CutoverGateVerdict.NO_GO, verdict);
        assertTrue(assessment.getVerdictJustification().contains("Service-owned data boundaries unresolved"));
    }

    @Test
    @DisplayName("Gate Invariant: Reject cutover when rollback plan has not been safely tested")
    void testGateRejectsUntestedRollbackPlan() {
        ServiceCutoverAssessment assessment = new ServiceCutoverAssessment(
                "hyrrapp-notification-service",
                "Email and Push Notifications",
                "services/hyrrapp-notification-service",
                "/api/v1/notifications"
        );
        assessment.setIndependentBuildVerified(true);
        assessment.setIndependentStartupVerified(true);
        assessment.setRuntimeConfigurationValid(true);
        assessment.setSecurityParityVerified(true);
        assessment.setTenantIsolationVerified(true);
        assessment.setApiCompatibilityVerified(true);
        assessment.setServiceOwnedDataVerified(true);
        assessment.setDatabaseMigrationSafe(true);
        // Rollback plan NOT tested
        assessment.setRollbackPlanTested(false);
        assessment.setPerformanceAccepted(true);
        assessment.setObservabilityConfigured(true);
        assessment.setDisasterRecoveryVerified(true);
        assessment.setHumanCutoverApproved(true);

        CutoverGateVerdict verdict = governanceEngine.evaluateGate(assessment);

        assertEquals(CutoverGateVerdict.NO_GO, verdict);
        assertTrue(assessment.getVerdictJustification().contains("Rollback procedures are not safely tested"));
    }

    @Test
    @DisplayName("Gate Invariant: Reject cutover when human authorization is absent (No automated self-approval)")
    void testGateRejectsWithoutHumanApproval() {
        ServiceCutoverAssessment assessment = new ServiceCutoverAssessment(
                "hyrrapp-profile-service",
                "Candidate and Recruiter Profiles",
                "services/hyrrapp-profile-service",
                "/api/v1/profiles"
        );
        // All technical prerequisites pass
        assessment.setIndependentBuildVerified(true);
        assessment.setIndependentStartupVerified(true);
        assessment.setRuntimeConfigurationValid(true);
        assessment.setSecurityParityVerified(true);
        assessment.setTenantIsolationVerified(true);
        assessment.setApiCompatibilityVerified(true);
        assessment.setServiceOwnedDataVerified(true);
        assessment.setDatabaseMigrationSafe(true);
        assessment.setRollbackPlanTested(true);
        assessment.setPerformanceAccepted(true);
        assessment.setObservabilityConfigured(true);
        assessment.setDisasterRecoveryVerified(true);
        // Human cutover approval is NOT recorded
        assessment.setHumanCutoverApproved(false);

        CutoverGateVerdict verdict = governanceEngine.evaluateGate(assessment);

        assertEquals(CutoverGateVerdict.NO_GO, verdict);
        assertTrue(assessment.getVerdictJustification().contains("human release owner cutover approval is NOT recorded"));
    }

    @Test
    @DisplayName("Gate Invariant: Block cutover if target database references forbidden port 5432")
    void testGateBlocksOnProhibitedPostgresPort5432() {
        ServiceCutoverAssessment assessment = new ServiceCutoverAssessment(
                "hyrrapp-company-service",
                "Company and Recruiter Management",
                "services/hyrrapp-company-service",
                "/api/v1/companies"
        );
        assessment.setDatabaseTargetPort("5432");

        CutoverGateVerdict verdict = governanceEngine.evaluateGate(assessment);

        assertEquals(CutoverGateVerdict.BLOCKED, verdict);
        assertTrue(assessment.getVerdictJustification().contains("prohibited PostgreSQL port 5432"));
    }

    @Test
    @DisplayName("Database Safety Gate: assertPostgresSafety throws SecurityException on port 5432")
    void testAssertPostgresSafetyThrowsOnPort5432() {
        assertThrows(SecurityException.class, () ->
                governanceEngine.assertPostgresSafety("jdbc:postgresql://localhost:5432/hyrrapp_prod"));

        assertThrows(SecurityException.class, () ->
                governanceEngine.assertPostgresSafety("5432"));

        // Safe disposable ports or H2 memory urls must pass without exception
        assertDoesNotThrow(() ->
                governanceEngine.assertPostgresSafety("jdbc:postgresql://localhost:5433/hyrrapp_disposable_test"));
        assertDoesNotThrow(() ->
                governanceEngine.assertPostgresSafety("jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1"));
    }

    @Test
    @DisplayName("Gate Success: GO verdict when all technical prerequisites and human approval are verified")
    void testGateApprovesWhenAllPrerequisitesAndHumanApprovalAreMet() {
        ServiceCutoverAssessment assessment = new ServiceCutoverAssessment(
                "hyrrapp-gateway",
                "Edge Ingress and Routing",
                "services/hyrrapp-gateway",
                "/*"
        );
        assessment.setIndependentBuildVerified(true);
        assessment.setIndependentStartupVerified(true);
        assessment.setRuntimeConfigurationValid(true);
        assessment.setSecurityParityVerified(true);
        assessment.setTenantIsolationVerified(true);
        assessment.setApiCompatibilityVerified(true);
        assessment.setServiceOwnedDataVerified(true);
        assessment.setDatabaseMigrationSafe(true);
        assessment.setRollbackPlanTested(true);
        assessment.setPerformanceAccepted(true);
        assessment.setObservabilityConfigured(true);
        assessment.setDisasterRecoveryVerified(true);
        assessment.setHumanCutoverApproved(true);
        assessment.setDatabaseTargetPort("5433");

        CutoverGateVerdict verdict = governanceEngine.evaluateGate(assessment);

        assertEquals(CutoverGateVerdict.GO, verdict);
        assertTrue(assessment.getVerdictJustification().contains("GO: All mandatory prerequisites verified"));
    }

    @Test
    @DisplayName("Traffic Routing: Blocks traffic shift when service verdict is not GO")
    void testTrafficRoutingRejectsUnapprovedService() {
        ServiceCutoverAssessment unapproved = new ServiceCutoverAssessment(
                "hyrrapp-billing-service",
                "Subscriptions and Invoicing",
                "services/hyrrapp-billing-service",
                "/api/v1/billing"
        );
        unapproved.setGateVerdict(CutoverGateVerdict.NO_GO);
        unapproved.setVerdictJustification("NO-GO: Unresolved data ownership");
        unapproved.setHumanCutoverApproved(false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                routingManager.adjustTraffic(unapproved, 10, "ReleaseManager", "Pilot launch"));

        assertTrue(ex.getMessage().contains("Cannot route traffic to 'hyrrapp-billing-service'"));
        assertEquals(0, routingManager.getCanaryPercentage("hyrrapp-billing-service"));
    }

    @Test
    @DisplayName("Traffic Routing: Deterministic cohort sticky routing and gradual percentage shifting")
    void testTrafficRoutingDeterministicStickyAllocation() {
        ServiceCutoverAssessment approved = new ServiceCutoverAssessment(
                "hyrrapp-gateway",
                "Edge Ingress",
                "services/hyrrapp-gateway",
                "/*"
        );
        approved.setGateVerdict(CutoverGateVerdict.GO);
        approved.setHumanCutoverApproved(true);

        // Initially 0% traffic
        assertEquals(0, routingManager.getCanaryPercentage("hyrrapp-gateway"));
        assertEquals(TrafficRoutingManager.RouteDestination.MONOLITH,
                routingManager.resolveDestination("hyrrapp-gateway", "tenant-alpha-123"));

        // Shift to 50%
        routingManager.adjustTraffic(approved, 50, "SRE-Lead", "Phase 1 Canary Rollout");
        assertEquals(50, routingManager.getCanaryPercentage("hyrrapp-gateway"));

        // Test determinism: Repeated calls with identical routing keys yield identical destinations
        TrafficRoutingManager.RouteDestination dest1 = routingManager.resolveDestination("hyrrapp-gateway", "tenant-alpha-123");
        TrafficRoutingManager.RouteDestination dest2 = routingManager.resolveDestination("hyrrapp-gateway", "tenant-alpha-123");
        assertEquals(dest1, dest2);

        // Audit trail must capture the transition
        assertEquals(1, routingManager.getAuditTrail().size());
        assertEquals("Phase 1 Canary Rollout", routingManager.getAuditTrail().get(0).reason());
    }

    @Test
    @DisplayName("Emergency Rollback: Instantly shifts traffic back to 100% Monolith with audit entry")
    void testEmergencyRollbackToMonolith() {
        ServiceCutoverAssessment approved = new ServiceCutoverAssessment(
                "hyrrapp-gateway",
                "Edge Ingress",
                "services/hyrrapp-gateway",
                "/*"
        );
        approved.setGateVerdict(CutoverGateVerdict.GO);
        approved.setHumanCutoverApproved(true);

        routingManager.adjustTraffic(approved, 25, "SRE-Lead", "Initial 25% test");
        assertEquals(25, routingManager.getCanaryPercentage("hyrrapp-gateway"));

        // Trigger emergency rollback
        routingManager.emergencyRollbackToMonolith("hyrrapp-gateway", "SRE-Oncall", "Detected elevated 5xx error rate (4.2%)");

        assertEquals(0, routingManager.getCanaryPercentage("hyrrapp-gateway"));
        assertEquals(TrafficRoutingManager.RouteDestination.MONOLITH,
                routingManager.resolveDestination("hyrrapp-gateway", "tenant-alpha-123"));

        // Audit trail contains 2 entries
        List<TrafficRoutingManager.RoutingAuditEntry> audit = routingManager.getAuditTrail();
        assertEquals(2, audit.size());
        assertTrue(audit.get(1).reason().contains("EMERGENCY ROLLBACK: Detected elevated 5xx error rate"));
    }

    @Test
    @DisplayName("Data Reconciliation: Verifies matching checksums and flags synthetic discrepancies")
    void testDataReconciliationChecksums() {
        Map<String, String> sourceData = Map.of(
                "user-101", "sha256-abc123456789",
                "user-102", "sha256-def987654321",
                "user-103", "sha256-ghi555666777"
        );

        Map<String, String> matchingTarget = Map.of(
                "user-101", "sha256-abc123456789",
                "user-102", "sha256-def987654321",
                "user-103", "sha256-ghi555666777"
        );

        CutoverGovernanceEngine.ReconciliationResult goodResult =
                governanceEngine.verifyDataReconciliation("hyrrapp-profile-service", sourceData, matchingTarget);
        assertTrue(goodResult.consistent());
        assertEquals(3, goodResult.matchingKeysCount());
        assertTrue(goodResult.mismatchedKeyIdentifiers().isEmpty());

        // Discrepancy scenario
        Map<String, String> corruptedTarget = Map.of(
                "user-101", "sha256-abc123456789",
                "user-102", "sha256-mismatch-corrupted",
                "user-103", "sha256-ghi555666777"
        );

        CutoverGovernanceEngine.ReconciliationResult badResult =
                governanceEngine.verifyDataReconciliation("hyrrapp-profile-service", sourceData, corruptedTarget);
        assertFalse(badResult.consistent());
        assertEquals(2, badResult.matchingKeysCount());
        assertEquals(1, badResult.mismatchedKeyIdentifiers().size());
        assertEquals("user-102", badResult.mismatchedKeyIdentifiers().get(0));
    }

    @Test
    @DisplayName("Monolith Decommissioning: Blocks decommissioning when active dependencies or rollback window remain")
    void testMonolithDecommissioningSafeguards() {
        // Scenario 1: Active dependencies remain -> IN_PROGRESS
        CutoverGovernanceEngine.DecommissioningAssessment assessment1 =
                governanceEngine.evaluateDecommissioningReadiness(
                        "com.hyrrapp.modules.company",
                        List.of("JobPostingRepository foreign key dependency", "Scheduled verification cron job"),
                        true,
                        true,
                        false
                );
        assertEquals(CutoverGovernanceEngine.DecommissioningStatus.IN_PROGRESS, assessment1.status());
        assertEquals(2, assessment1.blockingDependencies().size());

        // Scenario 2: Rollback window not expired -> IN_PROGRESS
        CutoverGovernanceEngine.DecommissioningAssessment assessment2 =
                governanceEngine.evaluateDecommissioningReadiness(
                        "com.hyrrapp.modules.notification",
                        List.of(),
                        true,
                        false, // window not expired
                        false
                );
        assertEquals(CutoverGovernanceEngine.DecommissioningStatus.IN_PROGRESS, assessment2.status());
        assertTrue(assessment2.blockingDependencies().get(0).contains("observation & rollback window has not expired"));

        // Scenario 3: All technical criteria met, awaiting human authorization -> READY_FOR_REVIEW
        CutoverGovernanceEngine.DecommissioningAssessment assessment3 =
                governanceEngine.evaluateDecommissioningReadiness(
                        "com.hyrrapp.modules.notification",
                        List.of(),
                        true,
                        true,
                        false // human approval absent
                );
        assertEquals(CutoverGovernanceEngine.DecommissioningStatus.READY_FOR_REVIEW, assessment3.status());
        assertTrue(assessment3.justification().contains("awaiting explicit human decommissioning approval"));

        // Scenario 4: Fully approved by human release authority -> APPROVED
        CutoverGovernanceEngine.DecommissioningAssessment assessment4 =
                governanceEngine.evaluateDecommissioningReadiness(
                        "com.hyrrapp.modules.notification",
                        List.of(),
                        true,
                        true,
                        true // human approval present
                );
        assertEquals(CutoverGovernanceEngine.DecommissioningStatus.APPROVED, assessment4.status());
    }
}

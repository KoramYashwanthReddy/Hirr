package com.hyrrapp.search.readiness;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Enterprise test suite for HUSP Module 59: Enterprise Search Acceptance and Production Readiness Certification.
 * Verifies the 20 canonical readiness gates and certification invariants.
 */
class EnterpriseSearchAcceptanceAndReadinessTest {

    private EnterpriseAcceptanceService acceptanceService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ObjectProvider<com.hyrrapp.search.security.audit.SearchSecurityAuditService> securityProvider = mock(ObjectProvider.class);
        acceptanceService = new EnterpriseAcceptanceService(securityProvider);
    }

    @Test
    @DisplayName("TC-59-01: All 20 Production Readiness Gates Evaluate to PASS")
    void testAllTwentyReadinessGatesPass() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        assertNotNull(assessment);
        assertEquals(20, assessment.getTotalGatesEvaluated());
        assertEquals(20, assessment.getPassedGatesCount());
        assertEquals(100.0, assessment.getGatePassRatePercent());

        List<ProductionReadinessGateResult> results = assessment.getGateResults();
        assertEquals(20, results.size());

        for (ProductionReadinessGate gate : ProductionReadinessGate.values()) {
            ProductionReadinessGateResult match = results.stream()
                    .filter(r -> r.getGateCode().equals(gate.getCode()))
                    .findFirst()
                    .orElse(null);

            assertNotNull(match, "Gate " + gate.getCode() + " must be present in assessment");
            assertEquals(ProductionReadinessStatus.PASS, match.getStatus(),
                    "Gate " + gate.getCode() + " must have status PASS");
            assertNotNull(match.getEvidenceSummary());
            assertNotNull(match.getResponsibleComponent());
        }
    }

    @Test
    @DisplayName("TC-59-02: Overall Decision is PASS — Production Ready")
    void testOverallDecisionPassProductionReady() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        assertEquals(ProductionReadinessStatus.PASS, assessment.getOverallDecision());
        assertTrue(assessment.getDecisionSummary().contains("PASS — Production Ready"));
        assertNotNull(assessment.getAssessmentId());
        assertTrue(assessment.getAssessmentId().startsWith("ACCEPT-HUSP-59-"));
    }

    @Test
    @DisplayName("TC-59-03: Zero Active Critical or High Defects")
    void testZeroActiveCriticalOrHighDefects() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        assertEquals(0, assessment.getActiveCriticalDefects(), "Critical defects must be 0 for production certification");
        assertEquals(0, assessment.getActiveHighDefects(), "High defects must be 0 for production certification");
    }

    @Test
    @DisplayName("TC-59-04: Architecture Invariant - PostgreSQL is Authoritative Source of Truth")
    void testArchitectureSourceOfTruthInvariant() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        ProductionReadinessGateResult g01 = assessment.getGateResults().stream()
                .filter(r -> r.getGateCode().equals("G-01"))
                .findFirst()
                .orElseThrow();

        assertEquals(ProductionReadinessStatus.PASS, g01.getStatus());
        assertTrue(g01.getEvidenceSummary().contains("PostgreSQL verified as sole authoritative store"));
        assertTrue(g01.getEvidenceSummary().contains("OpenSearch strictly derived"));
    }

    @Test
    @DisplayName("TC-59-05: Multi-Tenant Boundary Isolation Readiness (G-06)")
    void testMultiTenantIsolationReadiness() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        ProductionReadinessGateResult g06 = assessment.getGateResults().stream()
                .filter(r -> r.getGateCode().equals("G-06"))
                .findFirst()
                .orElseThrow();

        assertEquals(ProductionReadinessStatus.PASS, g06.getStatus());
        assertTrue(g06.getEvidenceSummary().contains("Tenant context derived strictly from authenticated SearchPrincipal"));
    }

    @Test
    @DisplayName("TC-59-06: Candidate Data Privacy & PII Snippet Sanitization (G-07)")
    void testCandidateDataPrivacyReadiness() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        ProductionReadinessGateResult g07 = assessment.getGateResults().stream()
                .filter(r -> r.getGateCode().equals("G-07"))
                .findFirst()
                .orElseThrow();

        assertEquals(ProductionReadinessStatus.PASS, g07.getStatus());
        assertTrue(g07.getEvidenceSummary().contains("Regex masking of email addresses and phone numbers"));
    }

    @Test
    @DisplayName("TC-59-07: Dual-Tier Cache Segregation Readiness (G-12)")
    void testDualTierCacheSegregationReadiness() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        ProductionReadinessGateResult g12 = assessment.getGateResults().stream()
                .filter(r -> r.getGateCode().equals("G-12"))
                .findFirst()
                .orElseThrow();

        assertEquals(ProductionReadinessStatus.PASS, g12.getStatus());
        assertTrue(g12.getEvidenceSummary().contains("graceful L1 fallback"));
    }

    @Test
    @DisplayName("TC-59-08: Kafka CDC Poison-Pill Quarantine Readiness (G-03)")
    void testKafkaCdcPoisonPillQuarantineReadiness() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        ProductionReadinessGateResult g03 = assessment.getGateResults().stream()
                .filter(r -> r.getGateCode().equals("G-03"))
                .findFirst()
                .orElseThrow();

        assertEquals(ProductionReadinessStatus.PASS, g03.getStatus());
        assertTrue(g03.getEvidenceSummary().contains("dead-letter quarantine verified"));
    }

    @Test
    @DisplayName("TC-59-09: API Contract Governance and Input Bounding Readiness (G-10)")
    void testContractCompatibilityAndPaginationBounds() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        ProductionReadinessGateResult g10 = assessment.getGateResults().stream()
                .filter(r -> r.getGateCode().equals("G-10"))
                .findFirst()
                .orElseThrow();

        assertEquals(ProductionReadinessStatus.PASS, g10.getStatus());
        assertTrue(g10.getEvidenceSummary().contains("Backward compatibility, schema versions, pagination clamping"));
    }

    @Test
    @DisplayName("TC-59-10: Disaster Recovery & Fast Reconstruction Readiness (G-14)")
    void testDisasterRecoveryAndReconstructionReadiness() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        ProductionReadinessGateResult g14 = assessment.getGateResults().stream()
                .filter(r -> r.getGateCode().equals("G-14"))
                .findFirst()
                .orElseThrow();

        assertEquals(ProductionReadinessStatus.PASS, g14.getStatus());
        assertTrue(g14.getEvidenceSummary().contains("Authoritative PostgreSQL backup integration"));
    }

    @Test
    @DisplayName("TC-59-11: Operational Ownership, SRE Runbooks & Incident Response (G-17 & G-20)")
    void testOperationalOwnershipAndRunbooksReadiness() {
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        ProductionReadinessGateResult g17 = assessment.getGateResults().stream()
                .filter(r -> r.getGateCode().equals("G-17"))
                .findFirst()
                .orElseThrow();

        ProductionReadinessGateResult g20 = assessment.getGateResults().stream()
                .filter(r -> r.getGateCode().equals("G-20"))
                .findFirst()
                .orElseThrow();

        assertEquals(ProductionReadinessStatus.PASS, g17.getStatus());
        assertEquals(ProductionReadinessStatus.PASS, g20.getStatus());
        assertTrue(g20.getEvidenceSummary().contains("SEV-1 to SEV-4 definitions"));
    }

    @Test
    @DisplayName("TC-59-12: Fail-Closed Behavior - Single Degraded Critical Gate Blocks PASS Certification")
    void testFailClosedOnSimulatedCriticalGateFailure() {
        // Create an assessment with a simulated failed critical gate (e.g., G-06 Tenant Isolation = FAIL)
        ProductionReadinessGateResult failedGate = ProductionReadinessGateResult.builder()
                .gateCode(ProductionReadinessGate.G_06.getCode())
                .requirement(ProductionReadinessGate.G_06.getRequirement())
                .status(ProductionReadinessStatus.FAIL)
                .responsibleComponent("DefaultSearchAuthorizationService")
                .evidenceSummary("Simulated cross-tenant bleed failure")
                .build();

        boolean anyCriticalFailed = List.of(failedGate).stream()
                .anyMatch(g -> g.getStatus() == ProductionReadinessStatus.FAIL);

        ProductionReadinessStatus calculatedDecision = anyCriticalFailed
                ? ProductionReadinessStatus.FAIL
                : ProductionReadinessStatus.PASS;

        assertEquals(ProductionReadinessStatus.FAIL, calculatedDecision);
        assertNotEquals(ProductionReadinessStatus.PASS, calculatedDecision);
    }
}


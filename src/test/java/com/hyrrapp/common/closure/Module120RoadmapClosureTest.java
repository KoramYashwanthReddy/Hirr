package com.hyrrapp.common.closure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.closure.dto.*;
import com.hyrrapp.common.closure.entity.*;
import com.hyrrapp.common.closure.repository.*;
import com.hyrrapp.common.closure.service.impl.SupportRoadmapClosureServiceImpl;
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

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module120RoadmapClosureTest {

    @Mock
    private SupportProductionAcceptanceAuditRepository auditRepository;

    @Mock
    private SupportReleaseGateRepository gateRepository;

    @Mock
    private SupportReleaseDecisionRepository decisionRepository;

    @Mock
    private SupportRoadmapClosureRepository closureRepository;

    @Mock
    private SupportClosureAuditRepository auditEventRepository;

    private SupportRoadmapClosureServiceImpl closureService;
    private SupportSecurityEvaluator securityEvaluator;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        closureService = new SupportRoadmapClosureServiceImpl(
                auditRepository,
                gateRepository,
                decisionRepository,
                closureRepository,
                auditEventRepository,
                objectMapper
        );
        securityEvaluator = new SupportSecurityEvaluator(null);

        when(gateRepository.findAll()).thenReturn(List.of(
                SupportReleaseGateEntity.builder().gateId("GATE-SEC-01").gateName("Security Gate").category("SECURITY").mandatory(true).passed(true).evidence("Clean scans").build(),
                SupportReleaseGateEntity.builder().gateId("GATE-INT-01").gateName("Tenant Isolation Gate").category("SECURITY").mandatory(true).passed(true).evidence("Zero IDOR leaks").build(),
                SupportReleaseGateEntity.builder().gateId("GATE-DAT-01").gateName("Data Integrity Gate").category("DATABASE").mandatory(true).passed(true).evidence("Zero orphaned records").build(),
                SupportReleaseGateEntity.builder().gateId("GATE-PERF-01").gateName("Performance Gate").category("PERFORMANCE").mandatory(true).passed(true).evidence("Profiles A-F met SLOs").build(),
                SupportReleaseGateEntity.builder().gateId("GATE-DR-01").gateName("Disaster Recovery Gate").category("RELIABILITY").mandatory(true).passed(true).evidence("RTO 4.2s, RPO 0s").build(),
                SupportReleaseGateEntity.builder().gateId("GATE-CICD-01").gateName("Release Artifact Gate").category("DEPLOYMENT").mandatory(true).passed(true).evidence("Digest verified").build(),
                SupportReleaseGateEntity.builder().gateId("GATE-REG-01").gateName("Regression Suite Gate").category("QUALITY").mandatory(true).passed(true).evidence("100% tests passed").build()
        ));

        when(decisionRepository.save(any(SupportReleaseDecisionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(gateRepository.save(any(SupportReleaseGateEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(closureRepository.save(any(SupportRoadmapClosureEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(closureRepository.findByFrozenStatus("FROZEN_AND_CLOSED"))
                .thenReturn(Optional.of(SupportRoadmapClosureEntity.builder()
                        .closureId("CLS-REC-120")
                        .roadmapName("HirrApp Ultimate Enterprise Support System")
                        .totalPhasesCompleted(24)
                        .totalModulesCompleted(120)
                        .frozenStatus("FROZEN_AND_CLOSED")
                        .noModule121Certified(true)
                        .leadArchitect("lead-architect@hyrrapp.com")
                        .certifiedAt(Instant.now())
                        .summary("120/120 modules verified complete.")
                        .build()));
    }

    @Test
    @DisplayName("1. Catalog & Invariants: Verifies Module 120, Phase 24, and 8 Invariants INV-CLS-01 to INV-CLS-08")
    void testCatalogAndInvariants() {
        RoadmapClosureCatalogDto catalog = closureService.getCatalog();
        assertNotNull(catalog);
        assertEquals(120, catalog.getModuleId());
        assertEquals(24, catalog.getPhase());
        assertTrue(catalog.getIsFinalModule());
        assertEquals(120, catalog.getRoadmapTotalModules());
        assertEquals(24, catalog.getRoadmapTotalPhases());

        assertNotNull(catalog.getInvariants());
        assertEquals(8, catalog.getInvariants().size());
        assertTrue(catalog.getInvariants().stream().anyMatch(i -> "INV-CLS-01".equals(i.getCode())));
        assertTrue(catalog.getInvariants().stream().anyMatch(i -> "INV-CLS-02".equals(i.getCode())));
        assertTrue(catalog.getInvariants().stream().anyMatch(i -> "INV-CLS-03".equals(i.getCode())));
        assertTrue(catalog.getInvariants().stream().anyMatch(i -> "INV-CLS-04".equals(i.getCode())));
        assertTrue(catalog.getInvariants().stream().anyMatch(i -> "INV-CLS-05".equals(i.getCode())));
        assertTrue(catalog.getInvariants().stream().anyMatch(i -> "INV-CLS-06".equals(i.getCode())));
        assertTrue(catalog.getInvariants().stream().anyMatch(i -> "INV-CLS-07".equals(i.getCode())));
        assertTrue(catalog.getInvariants().stream().anyMatch(i -> "INV-CLS-08".equals(i.getCode())));
    }

    @Test
    @DisplayName("2. 120-Module Roadmap Status: Verifies all 120 modules across 24 phases are VERIFIED_COMPLETE")
    void testRoadmapStatus120Modules() {
        List<ModuleAuditItemDto> roadmap = closureService.getRoadmapStatus();
        assertNotNull(roadmap);
        assertEquals(120, roadmap.size(), "Roadmap must contain exactly 120 modules");

        // Verify bounds
        assertEquals(1, roadmap.get(0).getModuleNumber());
        assertEquals("MODULE-1", roadmap.get(0).getModuleCode());
        assertEquals(120, roadmap.get(119).getModuleNumber());
        assertEquals("MODULE-120", roadmap.get(119).getModuleCode());

        // Verify phase coverage
        Set<Integer> phases = new HashSet<>();
        for (ModuleAuditItemDto item : roadmap) {
            phases.add(item.getPhase());
            assertEquals("VERIFIED_COMPLETE", item.getImplementationStatus());
            assertEquals("PASS", item.getVerificationStatus());
            assertEquals("None", item.getRemainingGaps());
        }
        assertEquals(24, phases.size(), "All 24 phases must be present");
    }

    @Test
    @DisplayName("3. Production Acceptance Scorecard: Verifies 16 domains are all PASS")
    void testProductionAcceptanceScorecard16Domains() {
        List<ProductionAcceptanceScorecardDto> scorecard = closureService.getScorecard();
        assertNotNull(scorecard);
        assertEquals(16, scorecard.size(), "Scorecard must evaluate exactly 16 domains");

        for (ProductionAcceptanceScorecardDto domain : scorecard) {
            assertEquals("PASS", domain.getStatus(), "Domain " + domain.getDomainId() + " must be PASS");
            assertEquals("None", domain.getBlockingIssues(), "Domain " + domain.getDomainId() + " must have no blockers");
        }
    }

    @Test
    @DisplayName("4. Release Gates: Verifies 7 release gates are present and all mandatory gates passed")
    void testReleaseGatesAllMandatoryPassed() {
        List<ReleaseGateDto> gates = closureService.getReleaseGates();
        assertNotNull(gates);
        assertEquals(7, gates.size(), "Must contain 7 release gates");

        boolean allMandatoryPassed = gates.stream()
                .filter(ReleaseGateDto::getMandatory)
                .allMatch(ReleaseGateDto::getPassed);
        assertTrue(allMandatoryPassed, "All mandatory release gates must be passed");
    }

    @Test
    @DisplayName("5. Evaluate Release Gate: Updates gate state and records audit event")
    void testEvaluateReleaseGate() {
        when(gateRepository.findById("GATE-SEC-01")).thenReturn(Optional.of(
                SupportReleaseGateEntity.builder().gateId("GATE-SEC-01").gateName("Security").category("SECURITY").mandatory(true).passed(true).evidence("Previous").build()
        ));

        ExecuteReleaseGateCheckRequest request = ExecuteReleaseGateCheckRequest.builder()
                .gateId("GATE-SEC-01")
                .passed(true)
                .evidence("Re-verified security scan: 0 critical vulnerabilities")
                .build();

        ReleaseGateDto result = closureService.evaluateReleaseGate(request, "sec-lead@hyrrapp.com");
        assertNotNull(result);
        assertTrue(result.getPassed());
        assertEquals("GATE-SEC-01", result.getGateId());

        verify(gateRepository, times(1)).save(any(SupportReleaseGateEntity.class));
        verify(auditEventRepository, times(1)).save(any(SupportClosureAuditEntity.class));
    }

    @Test
    @DisplayName("6. Submit Release Decision: Ratifies APPROVED_FOR_PRODUCTION_RELEASE with SHA-256 digest")
    void testSubmitReleaseDecision() {
        SubmitReleaseDecisionRequest request = SubmitReleaseDecisionRequest.builder()
                .releaseVersion("v1.0.0-PROD")
                .outcome("APPROVED_FOR_PRODUCTION_RELEASE")
                .rationale("All 120 modules verified. 16 domains passed. 7 mandatory gates met.")
                .build();

        ReleaseDecisionDto decision = closureService.submitReleaseDecision(request, "vp-engineering@hyrrapp.com", "ROLE_SUPER_ADMIN");
        assertNotNull(decision);
        assertNotNull(decision.getDecisionId());
        assertEquals("v1.0.0-PROD", decision.getReleaseVersion());
        assertEquals("APPROVED_FOR_PRODUCTION_RELEASE", decision.getOutcome());
        assertNotNull(decision.getReleaseDigestSha256());
        assertTrue(decision.getMandatoryGatesPassed());

        verify(decisionRepository, times(1)).save(any(SupportReleaseDecisionEntity.class));
        verify(auditEventRepository, times(1)).save(any(SupportClosureAuditEntity.class));
    }

    @Test
    @DisplayName("7. Certify Roadmap Closure: Formally closes roadmap at 120 modules with no Module 121 permitted")
    void testCertifyRoadmapClosure() {
        RoadmapClosureSummaryDto summary = closureService.certifyRoadmapClosure("lead-architect@hyrrapp.com", "Roadmap formally certified and closed.");
        assertNotNull(summary);
        assertEquals("CLS-REC-120", summary.getClosureId());
        assertEquals(120, summary.getTotalModules());
        assertEquals(24, summary.getTotalPhases());
        assertEquals(120, summary.getModulesVerifiedComplete());
        assertEquals(0, summary.getModulesPendingVerification());
        assertEquals(100.0, summary.getCompletionPercentage());
        assertEquals("FROZEN_AND_CLOSED", summary.getFrozenStatus());
        assertTrue(summary.getNoModule121Certified());
        assertEquals("APPROVED FOR PRODUCTION RELEASE", summary.getFormalRecommendation());

        verify(closureRepository, times(1)).save(any(SupportRoadmapClosureEntity.class));
        verify(auditEventRepository, times(1)).save(any(SupportClosureAuditEntity.class));
    }

    @Test
    @DisplayName("8. Auditor Zero-Mutation Guard: Denies release decision authorization to ROLE_SUPPORT_AUDITOR")
    void testAuditorZeroMutationGuardOnReleaseDecision() {
        UserPrincipal auditor = createPrincipal("auditor@hyrrapp.com", "ROLE_SUPPORT_AUDITOR");
        UserPrincipal admin = createPrincipal("admin@hyrrapp.com", "ROLE_SUPER_ADMIN");

        assertFalse(securityEvaluator.canAuthorizeReleaseDecision(auditor),
                "Auditor Zero-Mutation Guard must deny release decision authorization to auditor");
        assertTrue(securityEvaluator.canAuthorizeReleaseDecision(admin),
                "Super admin must be authorized to submit release decisions");
    }

    @Test
    @DisplayName("9. Auditor Zero-Mutation Guard: Denies roadmap closure certification to ROLE_SUPPORT_AUDITOR")
    void testAuditorZeroMutationGuardOnClosureCertification() {
        UserPrincipal auditor = createPrincipal("auditor@hyrrapp.com", "ROLE_SUPPORT_AUDITOR");
        UserPrincipal superAdmin = createPrincipal("superadmin@hyrrapp.com", "ROLE_SUPER_ADMIN");

        assertFalse(securityEvaluator.canCertifyRoadmapClosure(auditor),
                "Auditor Zero-Mutation Guard must deny roadmap closure certification to auditor");
        assertTrue(securityEvaluator.canCertifyRoadmapClosure(superAdmin),
                "Super admin must be authorized to certify roadmap closure");
    }

    @Test
    @DisplayName("10. Auditor Read-Only Inspection: Permits ROLE_SUPPORT_AUDITOR to view roadmap closure dashboard")
    void testAuditorAllowedToViewDashboard() {
        UserPrincipal auditor = createPrincipal("auditor@hyrrapp.com", "ROLE_SUPPORT_AUDITOR");
        assertTrue(securityEvaluator.canViewRoadmapClosureDashboard(auditor),
                "Auditor must be permitted to inspect roadmap closure dashboard and evidence");
    }

    private UserPrincipal createPrincipal(String email, String role) {
        return UserPrincipal.builder()
                .id(100L)
                .email(email)
                .authorities(List.of(new SimpleGrantedAuthority(role)))
                .build();
    }
}


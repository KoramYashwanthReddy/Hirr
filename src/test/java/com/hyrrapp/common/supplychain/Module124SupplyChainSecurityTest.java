package com.hyrrapp.common.supplychain;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.supplychain.dto.*;
import com.hyrrapp.common.supplychain.entity.*;
import com.hyrrapp.common.supplychain.repository.*;
import com.hyrrapp.common.supplychain.service.impl.SupplyChainSecurityServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module124SupplyChainSecurityTest {

    @Mock
    private DependencyInventoryRepository dependencyInventoryRepository;

    @Mock
    private DependencyVulnerabilityRepository dependencyVulnerabilityRepository;

    @Mock
    private VulnerabilityExceptionRepository vulnerabilityExceptionRepository;

    @Mock
    private SbomMetadataRepository sbomMetadataRepository;

    @Mock
    private SupplyChainAuditLedgerRepository auditLedgerRepository;

    private SupplyChainSecurityServiceImpl supplyChainService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal regularUserPrincipal;

    @BeforeEach
    void setUp() {
        supplyChainService = new SupplyChainSecurityServiceImpl(
                dependencyInventoryRepository,
                dependencyVulnerabilityRepository,
                vulnerabilityExceptionRepository,
                sbomMetadataRepository,
                auditLedgerRepository,
                new ObjectMapper()
        );
        supplyChainService.init();

        securityEvaluator = new SupportSecurityEvaluator(null);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"), new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        regularUserPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("user@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
    }

    @Test
    @DisplayName("Scenario 01: Catalog retrieval returns valid Phase 25 identity and 8 invariants")
    void testScenario01_GetCatalog() {
        SupplyChainCatalogDto catalog = supplyChainService.getCatalog();
        assertNotNull(catalog);
        assertEquals("HirrApp Ultimate Enterprise Support Platform", catalog.getSystem());
        assertEquals(25, catalog.getPhase());
        assertEquals("MODULE-124", catalog.getModuleCode());
        assertTrue(catalog.getInvariants().size() >= 8);
        assertTrue(catalog.getEcosystems().size() >= 2);
        assertTrue(catalog.getVulnerabilityLifecycleStates().size() >= 7);
        assertNotNull(catalog.getRemediationSlaDays());
    }

    @Test
    @DisplayName("Scenario 02: Supply chain summary computes health score and finding counts")
    void testScenario02_GetSummary() {
        List<DependencyInventoryEntity> mockDeps = List.of(
                DependencyInventoryEntity.builder().id(1L).componentPurl("pkg:maven/dep1").ecosystem("MAVEN").build(),
                DependencyInventoryEntity.builder().id(2L).componentPurl("pkg:npm/dep2").ecosystem("NPM").build()
        );
        when(dependencyInventoryRepository.findAll()).thenReturn(mockDeps);

        List<DependencyVulnerabilityEntity> mockVulns = List.of(
                DependencyVulnerabilityEntity.builder().id(1L).vulnerabilityId("V-1").severity("LOW").status("DETECTED").build()
        );
        when(dependencyVulnerabilityRepository.findAll()).thenReturn(mockVulns);
        when(vulnerabilityExceptionRepository.findByIsActive(true)).thenReturn(List.of());

        SupplyChainSummaryDto summary = supplyChainService.getSummary();
        assertNotNull(summary);
        assertEquals(2, summary.getTotalDependencies());
        assertEquals(1, summary.getMavenDependencies());
        assertEquals(1, summary.getNpmDependencies());
        assertEquals(1, summary.getTotalVulnerabilities());
        assertEquals(1, summary.getLowCount());
        assertEquals(1, summary.getPendingTriageCount());
        assertEquals(100, summary.getHealthScore()); // Low has no deduction
    }

    @Test
    @DisplayName("Scenario 03: Dependency inventory retrieval filters by ecosystem and scope")
    void testScenario03_GetDependencies_Filtering() {
        DependencyInventoryEntity mavenDep = DependencyInventoryEntity.builder().id(1L).componentPurl("pkg:maven/spring").ecosystem("MAVEN").scope("compile").build();
        when(dependencyInventoryRepository.findByEcosystem("MAVEN")).thenReturn(List.of(mavenDep));

        List<DependencyItemDto> result = supplyChainService.getDependencies("MAVEN", null);
        assertEquals(1, result.size());
        assertEquals("pkg:maven/spring", result.get(0).getComponentPurl());
    }

    @Test
    @DisplayName("Scenario 04: Vulnerability findings retrieval returns findings with exception status")
    void testScenario04_GetVulnerabilities() {
        DependencyVulnerabilityEntity vuln = DependencyVulnerabilityEntity.builder()
                .id(1L)
                .vulnerabilityId("VULN-100")
                .componentPurl("pkg:maven/poi")
                .cveId("CVE-2024-0001")
                .severity("MEDIUM")
                .cvssScore(new BigDecimal("5.5"))
                .summary("Sample issue")
                .status("MITIGATED")
                .build();
        when(dependencyVulnerabilityRepository.findAll()).thenReturn(List.of(vuln));
        when(vulnerabilityExceptionRepository.findByIsActive(true)).thenReturn(List.of());

        List<VulnerabilityFindingDto> result = supplyChainService.getVulnerabilities(null, null);
        assertEquals(1, result.size());
        assertEquals("VULN-100", result.get(0).getVulnerabilityId());
        assertFalse(result.get(0).getIsExceptionActive());
    }

    @Test
    @DisplayName("Scenario 05: Vulnerability triage transitions state to CONFIRMED with reachability assessment")
    void testScenario05_TriageVulnerability_Confirmed() {
        DependencyVulnerabilityEntity vuln = DependencyVulnerabilityEntity.builder()
                .id(1L)
                .vulnerabilityId("VULN-200")
                .componentPurl("pkg:maven/log4j")
                .cveId("CVE-2024-9999")
                .severity("HIGH")
                .status("DETECTED")
                .build();
        when(dependencyVulnerabilityRepository.findByVulnerabilityId("VULN-200")).thenReturn(Optional.of(vuln));
        when(vulnerabilityExceptionRepository.findByIsActive(true)).thenReturn(List.of());

        TriageVulnerabilityRequest req = TriageVulnerabilityRequest.builder()
                .vulnerabilityId("VULN-200")
                .newStatus("CONFIRMED")
                .reachabilityAssessment("Reachable via API logging filter")
                .reason("Confirmed attack vector")
                .build();

        VulnerabilityFindingDto result = supplyChainService.triageVulnerability(req, adminPrincipal, "127.0.0.1");

        assertNotNull(result);
        assertEquals("CONFIRMED", result.getStatus());
        assertEquals("Reachable via API logging filter", result.getReachabilityAssessment());
        verify(dependencyVulnerabilityRepository).save(vuln);
    }

    @Test
    @DisplayName("Scenario 06: Vulnerability triage transitions state to MITIGATED")
    void testScenario06_TriageVulnerability_Mitigated() {
        DependencyVulnerabilityEntity vuln = DependencyVulnerabilityEntity.builder()
                .id(2L)
                .vulnerabilityId("VULN-300")
                .componentPurl("pkg:maven/poi")
                .cveId("CVE-2024-45296")
                .severity("MEDIUM")
                .status("TRIAGED")
                .build();
        when(dependencyVulnerabilityRepository.findByVulnerabilityId("VULN-300")).thenReturn(Optional.of(vuln));
        when(vulnerabilityExceptionRepository.findByIsActive(true)).thenReturn(List.of());

        TriageVulnerabilityRequest req = TriageVulnerabilityRequest.builder()
                .vulnerabilityId("VULN-300")
                .newStatus("MITIGATED")
                .reachabilityAssessment("External entity resolution disabled")
                .reason("XML parser hardened")
                .build();

        VulnerabilityFindingDto result = supplyChainService.triageVulnerability(req, adminPrincipal, "127.0.0.1");

        assertEquals("MITIGATED", result.getStatus());
        verify(dependencyVulnerabilityRepository).save(vuln);
    }

    @Test
    @DisplayName("Scenario 07: Auditor Zero-Mutation Guard blocks auditor from triaging vulnerabilities")
    void testScenario07_AuditorZeroMutationGuard_TriageBlocked() {
        TriageVulnerabilityRequest req = TriageVulnerabilityRequest.builder()
                .vulnerabilityId("VULN-200")
                .newStatus("CONFIRMED")
                .build();

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                supplyChainService.triageVulnerability(req, auditorPrincipal, "127.0.0.1")
        );
        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));
    }

    @Test
    @DisplayName("Scenario 08: Exception registration creates time-bounded active exception")
    void testScenario08_RegisterException_Success() {
        DependencyVulnerabilityEntity vuln = DependencyVulnerabilityEntity.builder()
                .id(1L)
                .vulnerabilityId("VULN-400")
                .componentPurl("pkg:maven/commons-io")
                .cveId("CVE-2024-5555")
                .severity("HIGH")
                .status("CONFIRMED")
                .build();
        when(dependencyVulnerabilityRepository.findByVulnerabilityId("VULN-400")).thenReturn(Optional.of(vuln));

        CreateExceptionRequest req = CreateExceptionRequest.builder()
                .vulnerabilityId("VULN-400")
                .reason("Waiting for Spring Boot release")
                .riskAssessment("Low risk in non-exposed internal utility")
                .mitigationDetails("Input length limited to 1024 bytes")
                .durationDays(45)
                .build();

        VulnerabilityFindingDto result = supplyChainService.registerException(req, adminPrincipal, "127.0.0.1");

        assertNotNull(result);
        assertEquals("ACCEPTED_EXCEPTION", result.getStatus());

        ArgumentCaptor<VulnerabilityExceptionEntity> captor = ArgumentCaptor.forClass(VulnerabilityExceptionEntity.class);
        verify(vulnerabilityExceptionRepository).save(captor.capture());

        VulnerabilityExceptionEntity saved = captor.getValue();
        assertEquals("VULN-400", saved.getVulnerabilityId());
        assertEquals("admin@hyrrapp.com", saved.getApprovedBy());
        assertTrue(saved.getIsActive());
        assertTrue(saved.getExpiresAt().isAfter(Instant.now().plus(40, ChronoUnit.DAYS)));
    }

    @Test
    @DisplayName("Scenario 09: Non-administrator users are denied when approving exceptions")
    void testScenario09_NonAdminDeniedExceptionApproval() {
        CreateExceptionRequest req = CreateExceptionRequest.builder()
                .vulnerabilityId("VULN-400")
                .reason("Unauthorized exception attempt")
                .riskAssessment("None")
                .build();

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                supplyChainService.registerException(req, regularUserPrincipal, "127.0.0.1")
        );
        assertTrue(ex.getMessage().contains("Administrative role required"));
    }

    @Test
    @DisplayName("Scenario 10: Auditor Zero-Mutation Guard blocks auditor from approving exceptions")
    void testScenario10_AuditorZeroMutationGuard_ExceptionBlocked() {
        CreateExceptionRequest req = CreateExceptionRequest.builder()
                .vulnerabilityId("VULN-400")
                .reason("Auditor bypass attempt")
                .riskAssessment("None")
                .build();

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                supplyChainService.registerException(req, auditorPrincipal, "127.0.0.1")
        );
        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));
    }

    @Test
    @DisplayName("Scenario 11: Actively excepted vulnerabilities do not penalize health score")
    void testScenario11_HealthScore_ExemptionPolicy() {
        DependencyVulnerabilityEntity unexceptedCritical = DependencyVulnerabilityEntity.builder()
                .id(1L).vulnerabilityId("V-CRIT").severity("CRITICAL").status("DETECTED").build();
        DependencyVulnerabilityEntity exceptedHigh = DependencyVulnerabilityEntity.builder()
                .id(2L).vulnerabilityId("V-HIGH-EXC").severity("HIGH").status("ACCEPTED_EXCEPTION").build();

        when(dependencyVulnerabilityRepository.findAll()).thenReturn(List.of(unexceptedCritical, exceptedHigh));

        VulnerabilityExceptionEntity activeExc = VulnerabilityExceptionEntity.builder()
                .vulnerabilityId("V-HIGH-EXC").isActive(true).build();
        when(vulnerabilityExceptionRepository.findByIsActive(true)).thenReturn(List.of(activeExc));

        SupplyChainSummaryDto summary = supplyChainService.getSummary();
        // 100 - (1 * 25 for unexcepted critical) - (0 for excepted high) = 75
        assertEquals(75, summary.getHealthScore());
    }

    @Test
    @DisplayName("Scenario 12: CycloneDX SBOM summary returns component counts and distributions")
    void testScenario12_SbomSummary() {
        SbomMetadataEntity meta = SbomMetadataEntity.builder()
                .sbomId("SBOM-TEST")
                .specVersion("1.6")
                .format("CycloneDX")
                .serialNumber("urn:uuid:test-1234")
                .componentCount(156)
                .artifactSha256("698e0f37184a5b28c245c4065fd036dfce253b52f82fbb7113d81d36326cc249")
                .generatedAt(Instant.now())
                .build();
        when(sbomMetadataRepository.findFirstByOrderByGeneratedAtDesc()).thenReturn(Optional.of(meta));

        DependencyInventoryEntity dep = DependencyInventoryEntity.builder()
                .id(1L)
                .componentPurl("pkg:maven/spring@4.1.1")
                .license("Apache-2.0")
                .scope("compile")
                .build();
        when(dependencyInventoryRepository.findAll()).thenReturn(List.of(dep));

        SbomSummaryDto sbom = supplyChainService.getSbomSummary();
        assertNotNull(sbom);
        assertEquals("CycloneDX", sbom.getFormat());
        assertEquals("1.6", sbom.getSpecVersion());
        assertEquals(156, sbom.getComponentCount());
        assertTrue(sbom.getLicenseDistribution().containsKey("Apache-2.0"));
    }

    @Test
    @DisplayName("Scenario 13: Automated scan passes when unmitigated critical/high findings are zero")
    void testScenario13_AutomatedScan_Passing() {
        DependencyVulnerabilityEntity lowVuln = DependencyVulnerabilityEntity.builder()
                .id(1L).vulnerabilityId("V-LOW").severity("LOW").status("DETECTED").build();
        when(dependencyVulnerabilityRepository.findAll()).thenReturn(List.of(lowVuln));
        when(vulnerabilityExceptionRepository.findByIsActive(true)).thenReturn(List.of());

        AutomatedScanResultDto result = supplyChainService.runAutomatedScan(adminPrincipal, "127.0.0.1");
        assertNotNull(result);
        assertTrue(result.getIsPassing());
        assertEquals(0, result.getCriticalCount());
        assertEquals(0, result.getHighCount());
        assertTrue(result.getMessage().contains("PASSED"));
    }

    @Test
    @DisplayName("Scenario 14: Automated scan fails when unmitigated CRITICAL vulnerability is present")
    void testScenario14_AutomatedScan_FailsOnCritical() {
        DependencyVulnerabilityEntity critVuln = DependencyVulnerabilityEntity.builder()
                .id(1L).vulnerabilityId("V-CRIT").severity("CRITICAL").status("DETECTED").build();
        when(dependencyVulnerabilityRepository.findAll()).thenReturn(List.of(critVuln));
        when(vulnerabilityExceptionRepository.findByIsActive(true)).thenReturn(List.of());

        AutomatedScanResultDto result = supplyChainService.runAutomatedScan(adminPrincipal, "127.0.0.1");
        assertNotNull(result);
        assertFalse(result.getIsPassing());
        assertEquals(1, result.getCriticalCount());
        assertTrue(result.getMessage().contains("FAILED"));
    }

    @Test
    @DisplayName("Scenario 15: SHA-256 cryptographic audit ledger records 64-char digest")
    void testScenario15_AuditLedgerSha256() {
        supplyChainService.recordSupplyChainAudit("pkg:maven/spring@4.1.1", "SCAN_EXECUTED", "admin", "ROLE_ADMIN", "127.0.0.1", "SUCCESS", "Scan passed");

        ArgumentCaptor<SupplyChainAuditLedgerEntity> captor = ArgumentCaptor.forClass(SupplyChainAuditLedgerEntity.class);
        verify(auditLedgerRepository).save(captor.capture());

        SupplyChainAuditLedgerEntity saved = captor.getValue();
        assertNotNull(saved);
        assertEquals("SCAN_EXECUTED", saved.getAction());
        assertEquals(64, saved.getPayloadSha256().length());
    }

    @Test
    @DisplayName("Scenario 16: Security evaluator grants proper rights and enforces auditor guard")
    void testScenario16_SecurityEvaluatorRoleEnforcement() {
        // canViewSupplyChainDashboard
        assertTrue(securityEvaluator.canViewSupplyChainDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canViewSupplyChainDashboard(auditorPrincipal));
        assertFalse(securityEvaluator.canViewSupplyChainDashboard(regularUserPrincipal));

        // canManageSupplyChainSecurity
        assertTrue(securityEvaluator.canManageSupplyChainSecurity(adminPrincipal));
        assertFalse(securityEvaluator.canManageSupplyChainSecurity(auditorPrincipal), "Auditor must be blocked");
        assertFalse(securityEvaluator.canManageSupplyChainSecurity(regularUserPrincipal));

        // canApproveVulnerabilityException
        assertTrue(securityEvaluator.canApproveVulnerabilityException(adminPrincipal));
        assertFalse(securityEvaluator.canApproveVulnerabilityException(auditorPrincipal), "Auditor must be blocked");
        assertFalse(securityEvaluator.canApproveVulnerabilityException(regularUserPrincipal));
    }
}

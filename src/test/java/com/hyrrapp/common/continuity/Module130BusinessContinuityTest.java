package com.hyrrapp.common.continuity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.continuity.dto.*;
import com.hyrrapp.common.continuity.entity.*;
import com.hyrrapp.common.continuity.repository.*;
import com.hyrrapp.common.continuity.service.impl.BusinessContinuityServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module130BusinessContinuityTest {

    @Mock
    private ContinuityBiaFunctionRepository biaFunctionRepository;

    @Mock
    private ContinuityRecoveryObjectiveRepository recoveryObjectiveRepository;

    @Mock
    private ContinuityBackupInventoryRepository backupInventoryRepository;

    @Mock
    private ContinuityScenarioRepository scenarioRepository;

    @Mock
    private ContinuityRunbookRepository runbookRepository;

    @Mock
    private ContinuityDrillRepository drillRepository;

    @Mock
    private ContinuityReadinessCheckRepository readinessCheckRepository;

    @Mock
    private ContinuityAuditLedgerRepository auditLedgerRepository;

    private BusinessContinuityServiceImpl continuityService;
    private ObjectMapper objectMapper;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        continuityService = new BusinessContinuityServiceImpl(
                biaFunctionRepository,
                recoveryObjectiveRepository,
                backupInventoryRepository,
                scenarioRepository,
                runbookRepository,
                drillRepository,
                readinessCheckRepository,
                auditLedgerRepository,
                objectMapper
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("sre_lead@hyrrapp.io")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("compliance_auditor@hyrrapp.io")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("Scenario 01: getCatalog returns Module 130 metadata and 8 BCDR invariants")
    void test01_getCatalog_returnsModule130MetadataAndInvariants() {
        ContinuityCatalogDto catalog = continuityService.getCatalog();
        assertNotNull(catalog);
        assertEquals(26, catalog.getPhase());
        assertEquals("MODULE-130", catalog.getModule().getCode());
        assertEquals("ACTIVE", catalog.getModule().getStatus());
        assertNotNull(catalog.getGovernance().getInvariants());
        assertEquals(8, catalog.getGovernance().getInvariants().size());
        assertEquals(4, catalog.getGovernance().getTierClassification().size());
        assertEquals(12, catalog.getGovernance().getDisasterScenarios().size());
    }

    @Test
    @DisplayName("Scenario 02: getSummary aggregates BIA functions, objectives, backups, drills, and readiness status")
    void test02_getSummary_aggregatesContinuityMetrics() {
        ContinuityBiaFunctionEntity f1 = ContinuityBiaFunctionEntity.builder().tier("TIER_0").functionKey("F1").name("Auth").failureImpact("Lockout").build();
        ContinuityBiaFunctionEntity f2 = ContinuityBiaFunctionEntity.builder().tier("TIER_1").functionKey("F2").name("Tickets").failureImpact("Delay").build();
        when(biaFunctionRepository.findAllByOrderByTierAscFunctionKeyAsc()).thenReturn(List.of(f1, f2));

        ContinuityRecoveryObjectiveEntity o1 = ContinuityRecoveryObjectiveEntity.builder().objectiveId("OBJ-1").approvalStatus("APPROVED").complianceStatus("COMPLIANT").build();
        when(recoveryObjectiveRepository.findAllByOrderByObjectiveIdAsc()).thenReturn(List.of(o1));

        ContinuityBackupInventoryEntity b1 = ContinuityBackupInventoryEntity.builder().inventoryId("B1").lastBackupStatus("HEALTHY").build();
        when(backupInventoryRepository.findAllByOrderByInventoryIdAsc()).thenReturn(List.of(b1));

        ContinuityReadinessCheckEntity c1 = ContinuityReadinessCheckEntity.builder().checkId("C1").isBlocker(true).status("PASS").build();
        when(readinessCheckRepository.findAllByOrderByCheckIdAsc()).thenReturn(List.of(c1));

        ContinuitySummaryDto summary = continuityService.getSummary(adminPrincipal);
        assertNotNull(summary);
        assertEquals(2, summary.getTotalBiaFunctions());
        assertEquals(1, summary.getTier0Functions());
        assertEquals(1, summary.getTier1Functions());
        assertEquals(1, summary.getApprovedObjectives());
        assertEquals(1, summary.getHealthyBackupsCount());
        assertEquals(0, summary.getBlockingReadinessFailures());
        assertTrue(summary.isSystemReadyForService());
    }

    @Test
    @DisplayName("Scenario 03: listBiaFunctions filters functions by tier")
    void test03_listBiaFunctions_filtersByTier() {
        ContinuityBiaFunctionEntity f1 = ContinuityBiaFunctionEntity.builder().tier("TIER_0").functionKey("F1").name("Auth").failureImpact("Lockout").build();
        when(biaFunctionRepository.findByTierOrderByFunctionKeyAsc("TIER_0")).thenReturn(List.of(f1));

        List<ContinuityBiaFunctionDto> dtos = continuityService.listBiaFunctions("TIER_0", adminPrincipal);
        assertEquals(1, dtos.size());
        assertEquals("TIER_0", dtos.get(0).getTier());
    }

    @Test
    @DisplayName("Scenario 04: listRecoveryObjectives returns objectives and distinguishes approval status")
    void test04_listRecoveryObjectives_returnsObjectives() {
        ContinuityRecoveryObjectiveEntity o1 = ContinuityRecoveryObjectiveEntity.builder()
                .objectiveId("OBJ-01")
                .functionKey("FUNC-01")
                .category("AUTH")
                .targetRtoSeconds(900)
                .targetRpoSeconds(300)
                .approvalStatus("APPROVED")
                .complianceStatus("COMPLIANT")
                .build();
        when(recoveryObjectiveRepository.findAllByOrderByObjectiveIdAsc()).thenReturn(List.of(o1));

        List<ContinuityRecoveryObjectiveDto> result = continuityService.listRecoveryObjectives(null, adminPrincipal);
        assertEquals(1, result.size());
        assertEquals("OBJ-01", result.get(0).getObjectiveId());
        assertEquals("APPROVED", result.get(0).getApprovalStatus());
    }

    @Test
    @DisplayName("Scenario 05: approveRecoveryObjective transitions objective to APPROVED with audit trail")
    void test05_approveRecoveryObjective_approvesWithAudit() {
        ContinuityRecoveryObjectiveEntity o1 = ContinuityRecoveryObjectiveEntity.builder()
                .objectiveId("OBJ-PROV-01")
                .approvalStatus("PROVISIONAL")
                .build();
        when(recoveryObjectiveRepository.findByObjectiveId("OBJ-PROV-01")).thenReturn(Optional.of(o1));
        when(recoveryObjectiveRepository.save(any(ContinuityRecoveryObjectiveEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ApproveObjectiveRequest req = ApproveObjectiveRequest.builder()
                .decision("APPROVED")
                .justification("Verified via simulated load test drills")
                .build();

        ContinuityRecoveryObjectiveDto approved = continuityService.approveRecoveryObjective("OBJ-PROV-01", req, adminPrincipal);
        assertNotNull(approved);
        assertEquals("APPROVED", approved.getApprovalStatus());
        assertNotNull(approved.getApprovedAt());
        verify(auditLedgerRepository, times(1)).save(any(ContinuityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 06: approveRecoveryObjective rejects invalid decision value")
    void test06_approveRecoveryObjective_rejectsInvalidDecision() {
        ContinuityRecoveryObjectiveEntity o1 = ContinuityRecoveryObjectiveEntity.builder().objectiveId("OBJ-01").build();
        when(recoveryObjectiveRepository.findByObjectiveId("OBJ-01")).thenReturn(Optional.of(o1));

        ApproveObjectiveRequest req = ApproveObjectiveRequest.builder().decision("MAYBE").build();
        assertThrows(IllegalArgumentException.class, () ->
                continuityService.approveRecoveryObjective("OBJ-01", req, adminPrincipal));
    }

    @Test
    @DisplayName("Scenario 07: verifyBackupArtifact verifies healthy backup with matching SHA-256 digest")
    void test07_verifyBackupArtifact_verifiesMatchingChecksum() {
        ContinuityBackupInventoryEntity b1 = ContinuityBackupInventoryEntity.builder()
                .inventoryId("BKP-01")
                .lastBackupStatus("HEALTHY")
                .lastChecksumSha256("sha256-matching-hash-xyz")
                .build();
        when(backupInventoryRepository.findByInventoryId("BKP-01")).thenReturn(Optional.of(b1));
        when(backupInventoryRepository.save(any(ContinuityBackupInventoryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        VerifyBackupRequest req = VerifyBackupRequest.builder()
                .expectedChecksumSha256("sha256-matching-hash-xyz")
                .build();

        ContinuityBackupInventoryDto verified = continuityService.verifyBackupArtifact("BKP-01", req, adminPrincipal);
        assertNotNull(verified);
        assertEquals("HEALTHY", verified.getLastBackupStatus());
        verify(auditLedgerRepository, times(1)).save(any(ContinuityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 08: verifyBackupArtifact marks backup DEGRADED on checksum mismatch")
    void test08_verifyBackupArtifact_marksDegradedOnMismatch() {
        ContinuityBackupInventoryEntity b1 = ContinuityBackupInventoryEntity.builder()
                .inventoryId("BKP-02")
                .lastBackupStatus("HEALTHY")
                .lastChecksumSha256("actual-checksum-123")
                .build();
        when(backupInventoryRepository.findByInventoryId("BKP-02")).thenReturn(Optional.of(b1));
        when(backupInventoryRepository.save(any(ContinuityBackupInventoryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        VerifyBackupRequest req = VerifyBackupRequest.builder()
                .expectedChecksumSha256("tampered-checksum-456")
                .build();

        ContinuityBackupInventoryDto verified = continuityService.verifyBackupArtifact("BKP-02", req, adminPrincipal);
        assertNotNull(verified);
        assertEquals("DEGRADED", verified.getLastBackupStatus());
    }

    @Test
    @DisplayName("Scenario 09: listScenarios returns disaster scenarios with severity and strategies")
    void test09_listScenarios_returnsScenarios() {
        ContinuityScenarioEntity s1 = ContinuityScenarioEntity.builder()
                .scenarioId("SCEN-A")
                .scenarioCode("SCENARIO_A_DATABASE_UNAVAILABLE")
                .title("Database Down")
                .severity("CRITICAL")
                .recoveryStrategy("Restart PostgreSQL")
                .testedStatus("TESTED")
                .build();
        when(scenarioRepository.findAllByOrderByScenarioCodeAsc()).thenReturn(List.of(s1));

        List<ContinuityScenarioDto> scenarios = continuityService.listScenarios(null, adminPrincipal);
        assertEquals(1, scenarios.size());
        assertEquals("SCENARIO_A_DATABASE_UNAVAILABLE", scenarios.get(0).getScenarioCode());
        assertEquals("CRITICAL", scenarios.get(0).getSeverity());
    }

    @Test
    @DisplayName("Scenario 10: getRunbook returns execution steps, validation checks, and contacts")
    void test10_getRunbook_returnsDetails() {
        ContinuityRunbookEntity rb = ContinuityRunbookEntity.builder()
                .runbookId("RB-01")
                .title("PostgreSQL Failover Runbook")
                .scenarioCode("SCENARIO_A_DATABASE_UNAVAILABLE")
                .triggerConditions("DB connection pool exhausted")
                .preconditions("Host reachable")
                .requiredRoles("ROLE_ADMIN")
                .executionStepsJson("[\"Step 1: Check status\",\"Step 2: Restart\"]")
                .validationChecksJson("[\"Check SELECT 1\"]")
                .abortCriteria("Disk failure")
                .escalationContacts("sre-oncall@hyrrapp.io")
                .build();
        when(runbookRepository.findByRunbookId("RB-01")).thenReturn(Optional.of(rb));

        ContinuityRunbookDto dto = continuityService.getRunbook("RB-01", adminPrincipal);
        assertNotNull(dto);
        assertEquals("RB-01", dto.getRunbookId());
        assertTrue(dto.getExecutionStepsJson().contains("Step 1"));
    }

    @Test
    @DisplayName("Scenario 11: executeRecoveryDrill enforces Isolated Target Guard (INV-BCDR-03) rejecting PRODUCTION")
    void test11_executeRecoveryDrill_rejectsProductionTarget() {
        ExecuteDrillRequest req = ExecuteDrillRequest.builder()
                .scenarioCode("SCENARIO_A_DATABASE_UNAVAILABLE")
                .runbookId("RB-01")
                .backupReference("vault/backup.dump")
                .targetEnvironment("PRODUCTION") // Violation
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                continuityService.executeRecoveryDrill(req, adminPrincipal));
        verify(drillRepository, never()).save(any(ContinuityDrillEntity.class));
    }

    @Test
    @DisplayName("Scenario 12: executeRecoveryDrill executes in sandbox, computes SHA-256 evidence, and updates scenario")
    void test12_executeRecoveryDrill_executesInSandbox() {
        ExecuteDrillRequest req = ExecuteDrillRequest.builder()
                .scenarioCode("SCENARIO_A_DATABASE_UNAVAILABLE")
                .runbookId("RB-01")
                .backupReference("vault/backup.dump")
                .targetEnvironment("ISOLATED_SANDBOX")
                .durationSeconds(40)
                .rtoAchievedSeconds(320)
                .rpoAchievedSeconds(45)
                .notes("Clean execution")
                .build();

        ContinuityScenarioEntity scen = ContinuityScenarioEntity.builder()
                .scenarioCode("SCENARIO_A_DATABASE_UNAVAILABLE")
                .testedStatus("UNTESTED")
                .build();
        when(scenarioRepository.findByScenarioCode("SCENARIO_A_DATABASE_UNAVAILABLE")).thenReturn(Optional.of(scen));
        when(drillRepository.save(any(ContinuityDrillEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ContinuityDrillDto drill = continuityService.executeRecoveryDrill(req, adminPrincipal);
        assertNotNull(drill);
        assertEquals("COMPLETED", drill.getStatus());
        assertEquals("ISOLATED_SANDBOX", drill.getTargetEnvironment());
        assertNotNull(drill.getEvidenceChecksumSha256());
        assertTrue(drill.getRtoMet());
        assertTrue(drill.getRpoMet());
        assertEquals("TESTED", scen.getTestedStatus());
        assertNotNull(scen.getLastDrillAt());
        verify(auditLedgerRepository, times(1)).save(any(ContinuityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 13: listReadinessChecks retrieves return-to-service checks")
    void test13_listReadinessChecks_returnsChecks() {
        ContinuityReadinessCheckEntity c1 = ContinuityReadinessCheckEntity.builder()
                .checkId("RC-01")
                .checkKey("RC_DB_CONN")
                .checkName("Database Ping")
                .isBlocker(true)
                .status("PASS")
                .build();
        when(readinessCheckRepository.findAllByOrderByCheckIdAsc()).thenReturn(List.of(c1));

        List<ContinuityReadinessCheckDto> checks = continuityService.listReadinessChecks(null, adminPrincipal);
        assertEquals(1, checks.size());
        assertEquals("RC-01", checks.get(0).getCheckId());
        assertTrue(checks.get(0).getIsBlocker());
    }

    @Test
    @DisplayName("Scenario 14: updateReadinessCheck mutates check status with audit record")
    void test14_updateReadinessCheck_updatesStatus() {
        ContinuityReadinessCheckEntity c1 = ContinuityReadinessCheckEntity.builder()
                .checkId("RC-02")
                .checkKey("RC_MIGRATION")
                .status("PENDING")
                .isBlocker(true)
                .build();
        when(readinessCheckRepository.findByCheckId("RC-02")).thenReturn(Optional.of(c1));
        when(readinessCheckRepository.save(any(ContinuityReadinessCheckEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateReadinessCheckRequest req = UpdateReadinessCheckRequest.builder()
                .status("PASS")
                .failureDetails("Verified schema matches V295_44")
                .build();

        ContinuityReadinessCheckDto updated = continuityService.updateReadinessCheck("RC-02", req, adminPrincipal);
        assertNotNull(updated);
        assertEquals("PASS", updated.getStatus());
        verify(auditLedgerRepository, times(1)).save(any(ContinuityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 15: getSummary marks systemReadyForService false when a blocker check is in FAIL state")
    void test15_getSummary_marksDegradedOnBlockerFailure() {
        ContinuityReadinessCheckEntity c1 = ContinuityReadinessCheckEntity.builder()
                .checkId("RC-01")
                .isBlocker(true)
                .status("FAIL") // Blocker failed
                .build();
        when(readinessCheckRepository.findAllByOrderByCheckIdAsc()).thenReturn(List.of(c1));
        when(biaFunctionRepository.findAllByOrderByTierAscFunctionKeyAsc()).thenReturn(Collections.emptyList());
        when(recoveryObjectiveRepository.findAllByOrderByObjectiveIdAsc()).thenReturn(Collections.emptyList());
        when(backupInventoryRepository.findAllByOrderByInventoryIdAsc()).thenReturn(Collections.emptyList());
        when(scenarioRepository.findAllByOrderByScenarioCodeAsc()).thenReturn(Collections.emptyList());
        when(runbookRepository.findAllByOrderByRunbookIdAsc()).thenReturn(Collections.emptyList());
        when(drillRepository.findAllByOrderByStartedAtDesc()).thenReturn(Collections.emptyList());

        ContinuitySummaryDto summary = continuityService.getSummary(adminPrincipal);
        assertNotNull(summary);
        assertEquals(1, summary.getBlockingReadinessFailures());
        assertFalse(summary.isSystemReadyForService());
    }

    @Test
    @DisplayName("Scenario 16: getAuditLedger returns cryptographic audit records with SHA-256 digest")
    void test16_getAuditLedger_returnsEntries() {
        ContinuityAuditLedgerEntity e1 = ContinuityAuditLedgerEntity.builder()
                .eventId("AUD-01")
                .entityId("DRILL-01")
                .action("DRILL_EXECUTED")
                .sha256Checksum("sha256-digest-abc")
                .actor("sre_lead@hyrrapp.io")
                .build();
        when(auditLedgerRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(e1));

        List<ContinuityAuditLedgerDto> list = continuityService.getAuditLedger(null, adminPrincipal);
        assertEquals(1, list.size());
        assertEquals("DRILL-01", list.get(0).getEntityId());
        assertEquals("sha256-digest-abc", list.get(0).getSha256Checksum());
    }

    @Test
    @DisplayName("Scenario 17: Auditor Zero-Mutation Guard blocks ROLE_SUPPORT_AUDITOR from mutating drills, objectives, or checks")
    void test17_auditorZeroMutationGuard_deniesAuditorMutations() {
        ExecuteDrillRequest drillReq = ExecuteDrillRequest.builder()
                .scenarioCode("SCEN_A")
                .runbookId("RB-01")
                .backupReference("b.dump")
                .targetEnvironment("ISOLATED_SANDBOX")
                .build();
        assertThrows(AccessDeniedException.class, () ->
                continuityService.executeRecoveryDrill(drillReq, auditorPrincipal));

        ApproveObjectiveRequest approveReq = ApproveObjectiveRequest.builder().decision("APPROVED").build();
        assertThrows(AccessDeniedException.class, () ->
                continuityService.approveRecoveryObjective("OBJ-01", approveReq, auditorPrincipal));

        UpdateReadinessCheckRequest checkReq = UpdateReadinessCheckRequest.builder().status("PASS").build();
        assertThrows(AccessDeniedException.class, () ->
                continuityService.updateReadinessCheck("RC-01", checkReq, auditorPrincipal));

        VerifyBackupRequest bkpReq = VerifyBackupRequest.builder().build();
        assertThrows(AccessDeniedException.class, () ->
                continuityService.verifyBackupArtifact("BKP-01", bkpReq, auditorPrincipal));
    }
}


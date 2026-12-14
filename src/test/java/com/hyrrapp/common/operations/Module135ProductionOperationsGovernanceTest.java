package com.hyrrapp.common.operations;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.operations.dto.*;
import com.hyrrapp.common.operations.entity.*;
import com.hyrrapp.common.operations.repository.*;
import com.hyrrapp.common.operations.service.impl.ProductionOperationsServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module135ProductionOperationsGovernanceTest {

    @Mock
    private OpsChecklistItemRepository checklistItemRepository;

    @Mock
    private OpsReadinessAssessmentRepository assessmentRepository;

    @Mock
    private OpsReadinessItemResultRepository itemResultRepository;

    @Mock
    private OpsRunbookRepository runbookRepository;

    @Mock
    private OpsRunbookVersionRepository runbookVersionRepository;

    @Mock
    private OpsRunbookDrillRepository drillRepository;

    @Mock
    private OpsExceptionRepository exceptionRepository;

    @Mock
    private OpsRiskRepository riskRepository;

    private ProductionOperationsServiceImpl operationsService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        operationsService = new ProductionOperationsServiceImpl(
                checklistItemRepository,
                assessmentRepository,
                itemResultRepository,
                runbookRepository,
                runbookVersionRepository,
                drillRepository,
                exceptionRepository,
                riskRepository,
                objectMapper
        );
    }

    @Test
    @DisplayName("Scenario 01: getCatalog returns Module 135 metadata, Phase 31, and 8 invariants")
    void testScenario01_GetCatalog() {
        OpsCatalogDto catalog = operationsService.getCatalog();
        assertNotNull(catalog);
        assertEquals(31, catalog.getPhase());
        assertNotNull(catalog.getModule());
        assertEquals(135, catalog.getModule().get("id"));

        @SuppressWarnings("unchecked")
        List<Object> invariants = (List<Object>) catalog.getGovernance().get("invariants");
        assertEquals(8, invariants.size());
    }

    @Test
    @DisplayName("Scenario 02: getSummary aggregates checklist, assessment, runbook, drill, exception, and risk counts")
    void testScenario02_GetSummary() {
        when(checklistItemRepository.count()).thenReturn(24L);
        when(checklistItemRepository.findByCategory("APPLICATION")).thenReturn(List.of(new OpsChecklistItemEntity()));
        when(assessmentRepository.findAllByOrderByCreatedAtDesc()).thenReturn(Collections.emptyList());
        when(runbookRepository.count()).thenReturn(10L);
        when(runbookRepository.findByStatus("ACTIVE")).thenReturn(List.of(new OpsRunbookEntity()));
        when(drillRepository.count()).thenReturn(5L);
        when(exceptionRepository.findByStatus(anyString())).thenReturn(Collections.emptyList());
        when(riskRepository.count()).thenReturn(3L);

        OpsSummaryDto summary = operationsService.getSummary();
        assertNotNull(summary);
        assertEquals(24L, summary.getTotalChecklistItems());
        assertEquals(10L, summary.getTotalRunbooks());
        assertEquals(5L, summary.getTotalDrillsExecuted());
    }

    @Test
    @DisplayName("Scenario 03: getChecklistItems returns items filtered by dimension and status")
    void testScenario03_GetChecklistItems() {
        OpsChecklistItemEntity item = OpsChecklistItemEntity.builder()
                .itemId("CHK-APP-01")
                .category("APPLICATION")
                .title("Zero-Downtime Deployment Verification")
                .description("Canary release validation")
                .verificationMethod("AUTOMATED_INTEGRATION")
                .required(true)
                .blocking(true)
                .status("ACTIVE")
                .createdAt(Instant.now())
                .build();

        when(checklistItemRepository.findByCategory("APPLICATION")).thenReturn(List.of(item));

        List<OpsChecklistItemDto> items = operationsService.getChecklistItems("APPLICATION", null, null);
        assertEquals(1, items.size());
        assertEquals("CHK-APP-01", items.get(0).getItemId());
        assertTrue(items.get(0).isBlocking());
    }

    @Test
    @DisplayName("Scenario 04: createAssessment initializes assessment in IN_REVIEW with item results for active checklist items")
    void testScenario04_CreateAssessment() {
        CreateAssessmentRequest req = CreateAssessmentRequest.builder()
                .title("Production Readiness v2.5.0")
                .releaseVersion("2.5.0")
                .environment("PRODUCTION")
                .notes("Production cutover review")
                .build();

        OpsChecklistItemEntity item = OpsChecklistItemEntity.builder()
                .itemId("CHK-APP-01")
                .category("APPLICATION")
                .title("Canary validation")
                .required(true)
                .blocking(true)
                .status("ACTIVE")
                .build();

        when(checklistItemRepository.findByStatus("ACTIVE")).thenReturn(List.of(item));
        when(assessmentRepository.save(any(OpsReadinessAssessmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        OpsReadinessAssessmentDto dto = operationsService.createAssessment(req, "sre-lead@hyrrapp.internal", "ROLE_SRE");

        assertNotNull(dto);
        assertEquals("Production Readiness v2.5.0", dto.getTitle());
        assertEquals("IN_REVIEW", dto.getLifecycleStatus());
        assertEquals(1, dto.getTotalItems());
        verify(itemResultRepository, times(1)).saveAll(any());
    }

    @Test
    @DisplayName("Scenario 05: submitItemResult updates item outcome and generates evidence SHA-256 hash")
    void testScenario05_SubmitItemResult() {
        OpsReadinessAssessmentEntity assessment = OpsReadinessAssessmentEntity.builder()
                .assessmentId("ASSESS-001")
                .title("Release Assessment")
                .lifecycleStatus("IN_REVIEW")
                .build();

        when(assessmentRepository.findByAssessmentId("ASSESS-001")).thenReturn(Optional.of(assessment));
        when(itemResultRepository.findByAssessmentAssessmentIdAndItemId("ASSESS-001", "CHK-APP-01"))
                .thenReturn(Optional.empty());
        when(itemResultRepository.save(any(OpsReadinessItemResultEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        SubmitItemResultRequest req = SubmitItemResultRequest.builder()
                .outcome("PASS")
                .evidenceReference("Automated canary deployment logs")
                .notes("All health checks green")
                .build();

        OpsReadinessItemResultDto resultDto = operationsService.submitItemResult(
                "ASSESS-001", "CHK-APP-01", req, "sre@hyrrapp.internal", "ROLE_SRE");

        assertNotNull(resultDto);
        assertEquals("PASS", resultDto.getOutcome());
        assertNotNull(resultDto.getEvidenceHash());
        assertEquals(64, resultDto.getEvidenceHash().length());
    }

    @Test
    @DisplayName("Scenario 06: Blocker Gate (INV-OPS-02) marks assessment as BLOCKED when required blocking item fails without active exception")
    void testScenario06_BlockerGate_FailingItem() {
        OpsReadinessAssessmentEntity assessment = OpsReadinessAssessmentEntity.builder()
                .assessmentId("ASSESS-001")
                .lifecycleStatus("IN_REVIEW")
                .build();

        OpsChecklistItemEntity item = OpsChecklistItemEntity.builder()
                .itemId("CHK-DB-01")
                .blocking(true)
                .required(true)
                .build();

        OpsReadinessItemResultEntity result = OpsReadinessItemResultEntity.builder()
                .itemId("CHK-DB-01")
                .outcome("FAIL")
                .build();

        when(assessmentRepository.findByAssessmentId("ASSESS-001")).thenReturn(Optional.of(assessment));
        when(itemResultRepository.findByAssessmentAssessmentId("ASSESS-001")).thenReturn(List.of(result));
        when(checklistItemRepository.findByItemId("CHK-DB-01")).thenReturn(Optional.of(item));
        when(exceptionRepository.findByAssessmentIdAndItemIdAndStatus("ASSESS-001", "CHK-DB-01", "APPROVED"))
                .thenReturn(Optional.empty());
        when(assessmentRepository.save(any(OpsReadinessAssessmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        OpsReadinessAssessmentDto evaluated = operationsService.evaluateAssessment("ASSESS-001", "sre@hyrrapp.internal", "ROLE_SRE");

        assertEquals("BLOCKED", evaluated.getLifecycleStatus());
        assertEquals(1, evaluated.getBlockingFailures());
    }

    @Test
    @DisplayName("Scenario 07: Blocker Gate (INV-OPS-02) prevents approval when assessment is BLOCKED")
    void testScenario07_BlockerGate_ApprovalPrevented() {
        OpsReadinessAssessmentEntity assessment = OpsReadinessAssessmentEntity.builder()
                .assessmentId("ASSESS-001")
                .lifecycleStatus("BLOCKED")
                .blockingFailures(1)
                .build();

        OpsChecklistItemEntity item = OpsChecklistItemEntity.builder()
                .itemId("CHK-DB-01").blocking(true).required(true).build();
        OpsReadinessItemResultEntity result = OpsReadinessItemResultEntity.builder()
                .itemId("CHK-DB-01").outcome("FAIL").build();

        when(assessmentRepository.findByAssessmentId("ASSESS-001")).thenReturn(Optional.of(assessment));
        when(itemResultRepository.findByAssessmentAssessmentId("ASSESS-001")).thenReturn(List.of(result));
        when(checklistItemRepository.findByItemId("CHK-DB-01")).thenReturn(Optional.of(item));

        ApproveAssessmentRequest req = ApproveAssessmentRequest.builder()
                .decision("APPROVED")
                .notes("Attempting release approval")
                .build();

        assertThrows(BusinessException.class, () ->
                operationsService.approveAssessment("ASSESS-001", req, "lead@hyrrapp.internal", "ROLE_SUPPORT_ADMIN")
        );
    }

    @Test
    @DisplayName("Scenario 08: Time-Bounded Exception (INV-OPS-07) successfully unblocks assessment")
    void testScenario08_Exception_UnblocksAssessment() {
        OpsReadinessAssessmentEntity assessment = OpsReadinessAssessmentEntity.builder()
                .assessmentId("ASSESS-001")
                .lifecycleStatus("BLOCKED")
                .build();

        OpsChecklistItemEntity item = OpsChecklistItemEntity.builder()
                .itemId("CHK-SEC-01")
                .blocking(true)
                .required(true)
                .build();

        OpsReadinessItemResultEntity result = OpsReadinessItemResultEntity.builder()
                .itemId("CHK-SEC-01")
                .outcome("FAIL")
                .build();

        OpsExceptionEntity activeException = OpsExceptionEntity.builder()
                .exceptionId("EXC-001")
                .assessmentId("ASSESS-001")
                .itemId("CHK-SEC-01")
                .status("APPROVED")
                .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .build();

        when(assessmentRepository.findByAssessmentId("ASSESS-001")).thenReturn(Optional.of(assessment));
        when(itemResultRepository.findByAssessmentAssessmentId("ASSESS-001")).thenReturn(List.of(result));
        when(checklistItemRepository.findByItemId("CHK-SEC-01")).thenReturn(Optional.of(item));
        when(exceptionRepository.findByAssessmentIdAndItemIdAndStatus("ASSESS-001", "CHK-SEC-01", "APPROVED"))
                .thenReturn(Optional.of(activeException));
        when(assessmentRepository.save(any(OpsReadinessAssessmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        OpsReadinessAssessmentDto evaluated = operationsService.evaluateAssessment("ASSESS-001", "sre@hyrrapp.internal", "ROLE_SRE");

        assertEquals("IN_REVIEW", evaluated.getLifecycleStatus());
        assertEquals(0, evaluated.getBlockingFailures());
    }

    @Test
    @DisplayName("Scenario 09: Expired exception automatically reverts assessment to BLOCKED")
    void testScenario09_ExpiredException_RevertsToBlocked() {
        OpsReadinessAssessmentEntity assessment = OpsReadinessAssessmentEntity.builder()
                .assessmentId("ASSESS-001")
                .lifecycleStatus("IN_REVIEW")
                .build();

        OpsChecklistItemEntity item = OpsChecklistItemEntity.builder()
                .itemId("CHK-SEC-01")
                .blocking(true)
                .required(true)
                .build();

        OpsReadinessItemResultEntity result = OpsReadinessItemResultEntity.builder()
                .itemId("CHK-SEC-01")
                .outcome("FAIL")
                .build();

        // Expired 2 days ago
        OpsExceptionEntity expiredException = OpsExceptionEntity.builder()
                .exceptionId("EXC-001")
                .assessmentId("ASSESS-001")
                .itemId("CHK-SEC-01")
                .status("APPROVED")
                .expiresAt(Instant.now().minus(2, ChronoUnit.DAYS))
                .build();

        when(assessmentRepository.findByAssessmentId("ASSESS-001")).thenReturn(Optional.of(assessment));
        when(itemResultRepository.findByAssessmentAssessmentId("ASSESS-001")).thenReturn(List.of(result));
        when(checklistItemRepository.findByItemId("CHK-SEC-01")).thenReturn(Optional.of(item));
        when(exceptionRepository.findByAssessmentIdAndItemIdAndStatus("ASSESS-001", "CHK-SEC-01", "APPROVED"))
                .thenReturn(Optional.of(expiredException));
        when(assessmentRepository.save(any(OpsReadinessAssessmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        OpsReadinessAssessmentDto evaluated = operationsService.evaluateAssessment("ASSESS-001", "sre@hyrrapp.internal", "ROLE_SRE");

        assertEquals("BLOCKED", evaluated.getLifecycleStatus());
        assertEquals(1, evaluated.getBlockingFailures());
        assertEquals("EXPIRED", expiredException.getStatus());
    }

    @Test
    @DisplayName("Scenario 10: createException rejects past expiration date")
    void testScenario10_PastExpirationDate_Rejected() {
        CreateExceptionRequest req = CreateExceptionRequest.builder()
                .assessmentId("ASSESS-001")
                .itemId("CHK-APP-01")
                .reason("Temporary variance")
                .compensatingControls("Manual monitoring")
                .expiresAt(Instant.now().minus(1, ChronoUnit.HOURS))
                .build();

        assertThrows(BusinessException.class, () ->
                operationsService.createException(req, "sre@hyrrapp.internal", "ROLE_SRE")
        );
    }

    @Test
    @DisplayName("Scenario 11: createRunbook initializes runbook at version 1 and creates version snapshot (INV-OPS-03)")
    void testScenario11_CreateRunbook_Version1() {
        CreateRunbookRequest req = CreateRunbookRequest.builder()
                .runbookId("RB-OPS-TEST-01")
                .title("Database Failover Runbook")
                .category("DATABASE_FAILURE")
                .severity("CRITICAL")
                .symptoms("High replica lag, primary node unresponsive")
                .diagnosticSteps("Run select pg_is_in_recovery()")
                .remediationSteps("Promote secondary node")
                .rollbackSteps("Demote promoted node")
                .verificationSteps("Verify application read/write canary")
                .escalationCriteria("If lag exceeds 5 minutes escalate to Lead DBA")
                .build();

        when(runbookRepository.findByRunbookId("RB-OPS-TEST-01")).thenReturn(Optional.empty());
        when(runbookRepository.save(any(OpsRunbookEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        OpsRunbookDto runbookDto = operationsService.createRunbook(req, "dba@hyrrapp.internal", "ROLE_SRE");

        assertNotNull(runbookDto);
        assertEquals("RB-OPS-TEST-01", runbookDto.getRunbookId());
        assertEquals(1, runbookDto.getCurrentVersion());
        assertEquals("ACTIVE", runbookDto.getStatus());
        verify(runbookVersionRepository, times(1)).save(any(OpsRunbookVersionEntity.class));
    }

    @Test
    @DisplayName("Scenario 12: updateRunbook increments version to 2 and archives prior version snapshot (INV-OPS-03)")
    void testScenario12_UpdateRunbook_IncrementsVersion() {
        OpsRunbookEntity existing = OpsRunbookEntity.builder()
                .runbookId("RB-OPS-TEST-01")
                .title("Database Failover Runbook")
                .currentVersion(1)
                .status("ACTIVE")
                .build();

        when(runbookRepository.findByRunbookId("RB-OPS-TEST-01")).thenReturn(Optional.of(existing));
        when(runbookRepository.save(any(OpsRunbookEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateRunbookRequest req = UpdateRunbookRequest.builder()
                .title("Database Failover Runbook v2")
                .changeSummary("Added canary write check")
                .verificationSteps("Canary check added")
                .build();

        OpsRunbookDto updatedDto = operationsService.updateRunbook("RB-OPS-TEST-01", req, "dba@hyrrapp.internal", "ROLE_SRE");

        assertEquals(2, updatedDto.getCurrentVersion());
        assertEquals("Database Failover Runbook v2", updatedDto.getTitle());
        verify(runbookVersionRepository, times(1)).save(any(OpsRunbookVersionEntity.class));
    }

    @Test
    @DisplayName("Scenario 13: approveRunbook sets status to APPROVED, records approvedBy and approvedAt")
    void testScenario13_ApproveRunbook() {
        OpsRunbookEntity existing = OpsRunbookEntity.builder()
                .runbookId("RB-OPS-TEST-01")
                .status("IN_REVIEW")
                .build();

        when(runbookRepository.findByRunbookId("RB-OPS-TEST-01")).thenReturn(Optional.of(existing));
        when(runbookRepository.save(any(OpsRunbookEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        OpsRunbookDto approved = operationsService.approveRunbook("RB-OPS-TEST-01", "lead@hyrrapp.internal", "ROLE_SUPPORT_ADMIN");

        assertEquals("APPROVED", approved.getStatus());
        assertEquals("lead@hyrrapp.internal", approved.getApprovedBy());
        assertNotNull(approved.getApprovedAt());
    }

    @Test
    @DisplayName("Scenario 14: executeDrill executes non-destructive simulation and generates SHA-256 evidence hash (INV-OPS-05)")
    void testScenario14_ExecuteDrill_NonDestructive() {
        OpsRunbookEntity runbook = OpsRunbookEntity.builder()
                .runbookId("RB-OPS-TEST-01")
                .status("APPROVED")
                .build();

        when(runbookRepository.findByRunbookId("RB-OPS-TEST-01")).thenReturn(Optional.of(runbook));
        when(drillRepository.save(any(OpsRunbookDrillEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ExecuteDrillRequest req = ExecuteDrillRequest.builder()
                .runbookId("RB-OPS-TEST-01")
                .drillType("CONTROLLED_SIMULATION")
                .environment("STAGING")
                .durationMinutes(25)
                .findings("Standby node promoted within 45 seconds")
                .outcome("SUCCESS")
                .build();

        OpsRunbookDrillDto drillDto = operationsService.executeDrill(req, "sre@hyrrapp.internal", "ROLE_SRE");

        assertNotNull(drillDto);
        assertEquals("SUCCESS", drillDto.getOutcome());
        assertEquals(25, drillDto.getDurationMinutes());
        assertNotNull(drillDto.getEvidenceHash());
        assertEquals(64, drillDto.getEvidenceHash().length());
        assertNotNull(runbook.getLastExercisedAt());
    }

    @Test
    @DisplayName("Scenario 15: createRisk logs risk in OPEN status, updateRiskStatus resolves risk")
    void testScenario15_RiskLifecycle() {
        CreateRiskRequest req = CreateRiskRequest.builder()
                .title("Replication lag on analytics read replica")
                .description("Lag reaches 60s under peak ingestion")
                .severity("MEDIUM")
                .ownerEmail("dba@hyrrapp.internal")
                .mitigationPlan("Add query cache")
                .build();

        when(riskRepository.save(any(OpsRiskEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        OpsRiskDto createdRisk = operationsService.createRisk(req, "dba@hyrrapp.internal", "ROLE_SRE");
        assertNotNull(createdRisk);
        assertEquals("OPEN", createdRisk.getStatus());

        OpsRiskEntity existing = OpsRiskEntity.builder()
                .riskId(createdRisk.getRiskId())
                .status("OPEN")
                .build();

        when(riskRepository.findByRiskId(createdRisk.getRiskId())).thenReturn(Optional.of(existing));

        OpsRiskDto resolved = operationsService.updateRiskStatus(createdRisk.getRiskId(), "RESOLVED", "lead@hyrrapp.internal", "ROLE_SUPPORT_ADMIN");
        assertEquals("RESOLVED", resolved.getStatus());
    }

    @Test
    @DisplayName("Scenario 16: Auditor Zero-Mutation Guard (INV-OPS-04) denies createAssessment for ROLE_SUPPORT_AUDITOR")
    void testScenario16_AuditorGuard_CreateAssessment_Denied() {
        CreateAssessmentRequest req = CreateAssessmentRequest.builder()
                .title("Audit test")
                .build();

        assertThrows(SecurityException.class, () ->
                operationsService.createAssessment(req, "auditor@hyrrapp.internal", "ROLE_SUPPORT_AUDITOR")
        );
    }

    @Test
    @DisplayName("Scenario 17: Auditor Zero-Mutation Guard (INV-OPS-04) denies submitItemResult and approveAssessment for auditors")
    void testScenario17_AuditorGuard_AssessmentMutations_Denied() {
        SubmitItemResultRequest subReq = SubmitItemResultRequest.builder().outcome("PASS").build();
        ApproveAssessmentRequest appReq = ApproveAssessmentRequest.builder().decision("APPROVED").build();

        assertThrows(SecurityException.class, () ->
                operationsService.submitItemResult("ASSESS-001", "CHK-01", subReq, "auditor@hyrrapp.internal", "ROLE_SUPPORT_QUALITY_AUDITOR")
        );

        assertThrows(SecurityException.class, () ->
                operationsService.approveAssessment("ASSESS-001", appReq, "auditor@hyrrapp.internal", "ROLE_SUPPORT_AUDITOR")
        );
    }

    @Test
    @DisplayName("Scenario 18: Auditor Zero-Mutation Guard (INV-OPS-04) denies runbook, drill, exception, and risk mutations")
    void testScenario18_AuditorGuard_OperationsMutations_Denied() {
        CreateRunbookRequest rbReq = CreateRunbookRequest.builder().title("Runbook").build();
        ExecuteDrillRequest drlReq = ExecuteDrillRequest.builder().runbookId("RB-01").build();
        CreateExceptionRequest excReq = CreateExceptionRequest.builder().expiresAt(Instant.now().plus(1, ChronoUnit.DAYS)).build();
        CreateRiskRequest rskReq = CreateRiskRequest.builder().title("Risk").build();

        assertThrows(SecurityException.class, () -> operationsService.createRunbook(rbReq, "auditor@hyrrapp.internal", "ROLE_SUPPORT_AUDITOR"));
        assertThrows(SecurityException.class, () -> operationsService.executeDrill(drlReq, "auditor@hyrrapp.internal", "ROLE_SUPPORT_AUDITOR"));
        assertThrows(SecurityException.class, () -> operationsService.createException(excReq, "auditor@hyrrapp.internal", "ROLE_SUPPORT_AUDITOR"));
        assertThrows(SecurityException.class, () -> operationsService.createRisk(rskReq, "auditor@hyrrapp.internal", "ROLE_SUPPORT_AUDITOR"));
    }

    @Test
    @DisplayName("Scenario 19: Full End-to-End Production Readiness Lifecycle (Evaluation, Blocker, Exception, Approval)")
    void testScenario19_FullEndToEndLifecycle() {
        OpsReadinessAssessmentEntity assessment = OpsReadinessAssessmentEntity.builder()
                .assessmentId("ASSESS-PROD-2026")
                .title("Final Capstone Production Cutover")
                .lifecycleStatus("IN_REVIEW")
                .totalItems(2)
                .passedItems(1)
                .failedItems(1)
                .build();

        OpsChecklistItemEntity blockingItem = OpsChecklistItemEntity.builder()
                .itemId("CHK-REC-01")
                .title("Multi-Region Failover Validation")
                .blocking(true)
                .required(true)
                .build();

        OpsReadinessItemResultEntity passingResult = OpsReadinessItemResultEntity.builder()
                .itemId("CHK-APP-01")
                .outcome("PASS")
                .build();

        OpsReadinessItemResultEntity failingBlockingResult = OpsReadinessItemResultEntity.builder()
                .itemId("CHK-REC-01")
                .outcome("FAIL")
                .build();

        when(assessmentRepository.findByAssessmentId("ASSESS-PROD-2026")).thenReturn(Optional.of(assessment));
        when(itemResultRepository.findByAssessmentAssessmentId("ASSESS-PROD-2026"))
                .thenReturn(List.of(passingResult, failingBlockingResult));
        when(checklistItemRepository.findByItemId("CHK-REC-01")).thenReturn(Optional.of(blockingItem));
        when(assessmentRepository.save(any(OpsReadinessAssessmentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. Initial Evaluation -> Should be BLOCKED
        when(exceptionRepository.findByAssessmentIdAndItemIdAndStatus("ASSESS-PROD-2026", "CHK-REC-01", "APPROVED"))
                .thenReturn(Optional.empty());

        OpsReadinessAssessmentDto eval1 = operationsService.evaluateAssessment("ASSESS-PROD-2026", "sre@hyrrapp.internal", "ROLE_SRE");
        assertEquals("BLOCKED", eval1.getLifecycleStatus());
        assertEquals(1, eval1.getBlockingFailures());

        // 2. Granting time-bounded exception
        OpsExceptionEntity exception = OpsExceptionEntity.builder()
                .exceptionId("EXC-PROD-01")
                .assessmentId("ASSESS-PROD-2026")
                .itemId("CHK-REC-01")
                .status("APPROVED")
                .expiresAt(Instant.now().plus(48, ChronoUnit.HOURS))
                .build();

        when(exceptionRepository.findByAssessmentIdAndItemIdAndStatus("ASSESS-PROD-2026", "CHK-REC-01", "APPROVED"))
                .thenReturn(Optional.of(exception));

        // 3. Re-evaluation with active exception -> Transition to IN_REVIEW
        OpsReadinessAssessmentDto eval2 = operationsService.evaluateAssessment("ASSESS-PROD-2026", "sre@hyrrapp.internal", "ROLE_SRE");
        assertEquals("IN_REVIEW", eval2.getLifecycleStatus());
        assertEquals(0, eval2.getBlockingFailures());

        // 4. Final production approval sign-off
        ApproveAssessmentRequest approveReq = ApproveAssessmentRequest.builder()
                .decision("APPROVED")
                .notes("Production readiness verified with active DR exception")
                .build();

        OpsReadinessAssessmentDto approved = operationsService.approveAssessment("ASSESS-PROD-2026", approveReq, "lead@hyrrapp.internal", "ROLE_SUPPORT_ADMIN");
        assertEquals("APPROVED", approved.getLifecycleStatus());
        assertEquals("lead@hyrrapp.internal", approved.getApprovedBy());
        assertNotNull(approved.getApprovedAt());
    }
}

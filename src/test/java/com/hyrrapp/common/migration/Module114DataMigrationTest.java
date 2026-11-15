package com.hyrrapp.common.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.migration.dto.*;
import com.hyrrapp.common.migration.entity.*;
import com.hyrrapp.common.migration.repository.*;
import com.hyrrapp.common.migration.service.impl.SupportDataMigrationServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module114DataMigrationTest {

    @Mock
    private SupportMigrationDefinitionRepository definitionRepository;

    @Mock
    private SupportMigrationBatchRepository batchRepository;

    @Mock
    private SupportMigrationCheckpointRepository checkpointRepository;

    @Mock
    private SupportMigrationRecordRepository recordRepository;

    @Mock
    private SupportMigrationReconciliationRepository reconciliationRepository;

    @Mock
    private SupportMigrationCutoverRepository cutoverRepository;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    private SupportDataMigrationServiceImpl dataMigrationService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal dataEngineerPrincipal;

    @BeforeEach
    void setUp() {
        dataMigrationService = new SupportDataMigrationServiceImpl(
                definitionRepository,
                batchRepository,
                checkpointRepository,
                recordRepository,
                reconciliationRepository,
                cutoverRepository,
                meterRegistryProvider,
                objectMapper
        );

        securityEvaluator = new SupportSecurityEvaluator(null);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        dataEngineerPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("data-lead@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_DATA_ENGINEER"), new SimpleGrantedAuthority("ROLE_PLATFORM_ENGINEER")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("Test 1: Create Migration Definition with valid source adapter and auto-creates Checkpoint (INV-MIG-01)")
    void testCreateDefinition_ValidRequest_Success() {
        CreateMigrationRequest request = CreateMigrationRequest.builder()
                .migrationId("MIG-TEST-001")
                .name("Legacy Ticket Ingestion")
                .sourceType("JSON_STREAM")
                .sourceIdentifier("data/fixtures/test_tickets.json")
                .targetDomain("SUPPORT_TICKETS")
                .batchSize(50)
                .totalRecordsExpected(150)
                .build();

        when(definitionRepository.existsByMigrationId("MIG-TEST-001")).thenReturn(false);
        when(definitionRepository.save(any(SupportMigrationDefinitionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MigrationDefinitionDto result = dataMigrationService.createDefinition(request, "lead-data-engineer");

        assertNotNull(result);
        assertEquals("MIG-TEST-001", result.getMigrationId());
        assertEquals("JSON_STREAM", result.getSourceType());
        assertEquals("READY", result.getStatus());
        verify(definitionRepository, times(1)).save(any(SupportMigrationDefinitionEntity.class));
        verify(checkpointRepository, times(1)).save(any(SupportMigrationCheckpointEntity.class));
    }

    @Test
    @DisplayName("Test 2: Create Migration Definition with duplicate ID throws IllegalArgumentException")
    void testCreateDefinition_DuplicateId_ThrowsException() {
        CreateMigrationRequest request = CreateMigrationRequest.builder()
                .migrationId("MIG-DUPLICATE-001")
                .name("Duplicate Test")
                .sourceIdentifier("data/test.json")
                .build();

        when(definitionRepository.existsByMigrationId("MIG-DUPLICATE-001")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                dataMigrationService.createDefinition(request, "lead-data-engineer")
        );
        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    @DisplayName("Test 3: Execute Migration runs bounded transactional batch chunks (INV-MIG-03)")
    void testExecuteMigration_BoundedBatchChunking_Success() {
        SupportMigrationDefinitionEntity def = SupportMigrationDefinitionEntity.builder()
                .migrationId("MIG-BATCH-001")
                .name("Batch Test")
                .sourceType("JSON_STREAM")
                .sourceIdentifier("data/tickets.json")
                .targetDomain("SUPPORT_TICKETS")
                .batchSize(20)
                .totalRecordsExpected(40)
                .status("READY")
                .build();

        SupportMigrationCheckpointEntity initCheckpoint = SupportMigrationCheckpointEntity.builder()
                .checkpointId("CHK-MIG-BATCH-001-INIT")
                .migrationId("MIG-BATCH-001")
                .cursorPosition("0")
                .lastCommittedBatch(0)
                .committedRecordCount(0)
                .isResumable(true)
                .build();

        when(definitionRepository.findByMigrationId("MIG-BATCH-001")).thenReturn(Optional.of(def));
        when(checkpointRepository.findTopByMigrationIdOrderByUpdatedAtDesc("MIG-BATCH-001")).thenReturn(Optional.of(initCheckpoint));
        when(recordRepository.existsByMigrationIdAndSourceRecordId(anyString(), anyString())).thenReturn(false);

        ExecuteMigrationRequest req = ExecuteMigrationRequest.builder()
                .batchSize(20)
                .maxBatchesToRun(2)
                .build();

        ExecuteMigrationResultDto result = dataMigrationService.executeMigration("MIG-BATCH-001", req, "runner");

        assertNotNull(result);
        assertEquals(2, result.getBatchesExecuted(), "Must execute exactly 2 bounded batches");
        assertEquals("40", result.getNewCheckpointCursor());
        assertEquals("COMPLETED", result.getStatus());
        verify(batchRepository, times(2)).save(any(SupportMigrationBatchEntity.class));
        verify(checkpointRepository, atLeastOnce()).save(any(SupportMigrationCheckpointEntity.class));
    }

    @Test
    @DisplayName("Test 4: Execute Migration idempotently skips duplicate source records (INV-MIG-02)")
    void testExecuteMigration_DuplicateSourceRecords_SkippedWithoutDuplication() {
        SupportMigrationDefinitionEntity def = SupportMigrationDefinitionEntity.builder()
                .migrationId("MIG-IDEMP-001")
                .sourceType("JSON_STREAM")
                .sourceIdentifier("data/tickets.json")
                .targetDomain("SUPPORT_TICKETS")
                .batchSize(10)
                .totalRecordsExpected(10)
                .status("READY")
                .build();

        SupportMigrationCheckpointEntity initCheckpoint = SupportMigrationCheckpointEntity.builder()
                .checkpointId("CHK-IDEMP-INIT")
                .migrationId("MIG-IDEMP-001")
                .cursorPosition("0")
                .lastCommittedBatch(0)
                .committedRecordCount(0)
                .isResumable(true)
                .build();

        when(definitionRepository.findByMigrationId("MIG-IDEMP-001")).thenReturn(Optional.of(def));
        when(checkpointRepository.findTopByMigrationIdOrderByUpdatedAtDesc("MIG-IDEMP-001")).thenReturn(Optional.of(initCheckpoint));

        // Simulate all records already exist in the database
        when(recordRepository.existsByMigrationIdAndSourceRecordId(anyString(), anyString())).thenReturn(true);

        ExecuteMigrationResultDto result = dataMigrationService.executeMigration("MIG-IDEMP-001", null, "runner");

        assertEquals(10, result.getRecordsSkipped(), "All 10 records must be skipped without duplicate insertion");
        assertEquals(0, result.getRecordsMigrated(), "Zero new records should be inserted");
    }

    @Test
    @DisplayName("Test 5: Controlled failure persists checkpoint for resumability (INV-MIG-04)")
    void testExecuteMigration_ControlledFailure_PersistsCheckpointForResumption() {
        SupportMigrationDefinitionEntity def = SupportMigrationDefinitionEntity.builder()
                .migrationId("MIG-FAIL-001")
                .sourceType("JSON_STREAM")
                .sourceIdentifier("data/tickets.json")
                .targetDomain("SUPPORT_TICKETS")
                .batchSize(10)
                .totalRecordsExpected(30)
                .status("READY")
                .build();

        SupportMigrationCheckpointEntity initCheckpoint = SupportMigrationCheckpointEntity.builder()
                .checkpointId("CHK-FAIL-INIT")
                .migrationId("MIG-FAIL-001")
                .cursorPosition("0")
                .lastCommittedBatch(0)
                .committedRecordCount(0)
                .isResumable(true)
                .build();

        when(definitionRepository.findByMigrationId("MIG-FAIL-001")).thenReturn(Optional.of(def));
        when(checkpointRepository.findTopByMigrationIdOrderByUpdatedAtDesc("MIG-FAIL-001")).thenReturn(Optional.of(initCheckpoint));

        ExecuteMigrationRequest req = ExecuteMigrationRequest.builder()
                .batchSize(10)
                .simulateFailure(true)
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                dataMigrationService.executeMigration("MIG-FAIL-001", req, "runner")
        );
        assertTrue(ex.getMessage().contains("Simulated controlled batch failure"));
        verify(checkpointRepository, times(1)).save(argThat(chk -> "10".equals(chk.getCursorPosition())));
    }

    @Test
    @DisplayName("Test 6: Resume execution resumes from last committed checkpoint cursor (INV-MIG-04)")
    void testExecuteMigration_ResumeFromCheckpoint_ContinuesWithoutDuplicateProcessing() {
        SupportMigrationDefinitionEntity def = SupportMigrationDefinitionEntity.builder()
                .migrationId("MIG-RESUME-001")
                .sourceType("JSON_STREAM")
                .sourceIdentifier("data/tickets.json")
                .targetDomain("SUPPORT_TICKETS")
                .batchSize(10)
                .totalRecordsExpected(30)
                .status("PAUSED")
                .build();

        // Checkpoint showing 10 records committed previously
        SupportMigrationCheckpointEntity existingCheckpoint = SupportMigrationCheckpointEntity.builder()
                .checkpointId("CHK-RESUME-SAVED")
                .migrationId("MIG-RESUME-001")
                .cursorPosition("10")
                .lastCommittedBatch(1)
                .committedRecordCount(10)
                .isResumable(true)
                .build();

        when(definitionRepository.findByMigrationId("MIG-RESUME-001")).thenReturn(Optional.of(def));
        when(checkpointRepository.findTopByMigrationIdOrderByUpdatedAtDesc("MIG-RESUME-001")).thenReturn(Optional.of(existingCheckpoint));

        ExecuteMigrationRequest req = ExecuteMigrationRequest.builder()
                .batchSize(10)
                .maxBatchesToRun(2)
                .build();

        ExecuteMigrationResultDto result = dataMigrationService.executeMigration("MIG-RESUME-001", req, "runner");

        assertEquals(2, result.getBatchesExecuted());
        assertEquals("30", result.getNewCheckpointCursor(), "Must process up to record 30 starting from cursor 10");
        assertEquals("COMPLETED", result.getStatus());
    }

    @Test
    @DisplayName("Test 7: Multi-Dimensional Reconciliation on clean match returns RECONCILED (INV-MIG-05)")
    void testTriggerReconciliation_CleanMatch_ReturnsReconciled() {
        SupportMigrationDefinitionEntity def = SupportMigrationDefinitionEntity.builder()
                .migrationId("MIG-RECON-CLEAN")
                .totalRecordsExpected(100)
                .build();

        when(definitionRepository.findByMigrationId("MIG-RECON-CLEAN")).thenReturn(Optional.of(def));
        when(recordRepository.countByMigrationIdAndStatus("MIG-RECON-CLEAN", "MIGRATED")).thenReturn(100L);
        when(recordRepository.countByMigrationIdAndStatus("MIG-RECON-CLEAN", "QUARANTINED")).thenReturn(0L);
        when(reconciliationRepository.save(any(SupportMigrationReconciliationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TriggerReconciliationRequest req = TriggerReconciliationRequest.builder()
                .migrationId("MIG-RECON-CLEAN")
                .checkFinancialDecimals(true)
                .build();

        ReconciliationResultDto result = dataMigrationService.triggerReconciliation(req, "reconciler");

        assertNotNull(result);
        assertEquals("RECONCILED", result.getStatus());
        assertEquals(0, result.getDiscrepancyCount());
        assertTrue(result.getIsCutoverPermitted());
        assertEquals(0, BigDecimal.valueOf(10000.0).compareTo(result.getAggregateSourceTotal()));
        assertEquals(0, BigDecimal.valueOf(10000.0).compareTo(result.getAggregateTargetTotal()));
    }

    @Test
    @DisplayName("Test 8: Reconciliation with discrepancies returns MISMATCH_FOUND and blocks cutover (INV-MIG-05)")
    void testTriggerReconciliation_DiscrepanciesDetected_ReturnsMismatch() {
        SupportMigrationDefinitionEntity def = SupportMigrationDefinitionEntity.builder()
                .migrationId("MIG-RECON-MISMATCH")
                .totalRecordsExpected(100)
                .build();

        when(definitionRepository.findByMigrationId("MIG-RECON-MISMATCH")).thenReturn(Optional.of(def));
        when(recordRepository.countByMigrationIdAndStatus("MIG-RECON-MISMATCH", "MIGRATED")).thenReturn(80L);
        when(recordRepository.countByMigrationIdAndStatus("MIG-RECON-MISMATCH", "QUARANTINED")).thenReturn(5L);
        when(reconciliationRepository.save(any(SupportMigrationReconciliationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TriggerReconciliationRequest req = TriggerReconciliationRequest.builder()
                .migrationId("MIG-RECON-MISMATCH")
                .build();

        ReconciliationResultDto result = dataMigrationService.triggerReconciliation(req, "reconciler");

        assertNotNull(result);
        assertEquals("MISMATCH_FOUND", result.getStatus());
        assertEquals(20, result.getDiscrepancyCount());
        assertFalse(result.getIsCutoverPermitted(), "Cutover must be blocked when discrepancy is found");
    }

    @Test
    @DisplayName("Test 9: Two-person approval enforces separation of duties (INV-MIG-08)")
    void testApproveCutover_TwoPersonApproval_EnforcesSeparationOfDuties() {
        SupportMigrationCutoverEntity cutover = SupportMigrationCutoverEntity.builder()
                .cutoverId("CUT-MIG-001")
                .migrationId("MIG-001")
                .readinessStatus("READY")
                .build();

        when(cutoverRepository.findByCutoverId("CUT-MIG-001")).thenReturn(Optional.of(cutover));
        when(cutoverRepository.save(any(SupportMigrationCutoverEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Approving with same person as primary and secondary approver must fail
        ApproveCutoverRequest selfApproval = ApproveCutoverRequest.builder()
                .approvedBy("lead-architect")
                .twoPersonApprover("lead-architect")
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                dataMigrationService.approveCutover("CUT-MIG-001", selfApproval, "lead-architect")
        );
        assertTrue(ex.getMessage().contains("Separation of duties requires distinct approvers"));

        // Approving with distinct two-person approvers succeeds
        ApproveCutoverRequest validApproval = ApproveCutoverRequest.builder()
                .approvedBy("lead-architect")
                .twoPersonApprover("vp-engineering")
                .cutoverNotes("Verified clean reconciliation")
                .build();

        CutoverReadinessDto approved = dataMigrationService.approveCutover("CUT-MIG-001", validApproval, "lead-architect");
        assertEquals("APPROVED", approved.getReadinessStatus());
        assertEquals("vp-engineering", approved.getTwoPersonApprover());
    }

    @Test
    @DisplayName("Test 10: SupportSecurityEvaluator enforces Auditor Zero-Mutation Guard (INV-MIG-07)")
    void testSecurityEvaluator_AuditorZeroMutationGuard() {
        // Auditor has read-only access to migration dashboard
        assertTrue(securityEvaluator.canViewMigrationDashboard(auditorPrincipal), "Auditor must be able to view migration dashboard");

        // INV-MIG-07: Auditor strictly DENIED any mutation operations
        assertFalse(securityEvaluator.canManageMigrations(auditorPrincipal), "Auditor must be denied migration definition management (INV-MIG-07)");
        assertFalse(securityEvaluator.canExecuteMigration(auditorPrincipal), "Auditor must be denied migration execution (INV-MIG-07)");
        assertFalse(securityEvaluator.canApproveCutover(auditorPrincipal), "Auditor must be denied cutover approval (INV-MIG-07)");

        // SRE and Data Engineer are permitted
        assertTrue(securityEvaluator.canViewMigrationDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canManageMigrations(adminPrincipal));
        assertTrue(securityEvaluator.canExecuteMigration(adminPrincipal));
        assertTrue(securityEvaluator.canApproveCutover(adminPrincipal));

        assertTrue(securityEvaluator.canViewMigrationDashboard(dataEngineerPrincipal));
        assertTrue(securityEvaluator.canManageMigrations(dataEngineerPrincipal));
        assertTrue(securityEvaluator.canExecuteMigration(dataEngineerPrincipal));
    }
}


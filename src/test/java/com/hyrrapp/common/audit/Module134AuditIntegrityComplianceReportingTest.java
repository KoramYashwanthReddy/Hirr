package com.hyrrapp.common.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.audit.dto.*;
import com.hyrrapp.common.audit.entity.*;
import com.hyrrapp.common.audit.repository.*;
import com.hyrrapp.common.audit.service.impl.EnterpriseAuditIntegrityServiceImpl;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.CorrelationContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module134AuditIntegrityComplianceReportingTest {

    @Mock
    private AuditPlatformEventRepository eventRepository;

    @Mock
    private AuditChainPartitionRepository partitionRepository;

    @Mock
    private AuditIntegrityCheckpointRepository checkpointRepository;

    @Mock
    private AuditEvidenceRepository evidenceRepository;

    @Mock
    private AuditRetentionPolicyRepository retentionPolicyRepository;

    @Mock
    private AuditLegalHoldRepository legalHoldRepository;

    @Mock
    private AuditComplianceReportRepository reportRepository;

    @Mock
    private AuditRetentionRunRepository retentionRunRepository;

    private EnterpriseAuditIntegrityServiceImpl auditService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        auditService = new EnterpriseAuditIntegrityServiceImpl(
                eventRepository,
                partitionRepository,
                checkpointRepository,
                evidenceRepository,
                retentionPolicyRepository,
                legalHoldRepository,
                reportRepository,
                retentionRunRepository,
                objectMapper
        );
    }

    @Test
    @DisplayName("Scenario 01: getCatalog returns Module 134 metadata, Phase 30, and 8 invariants")
    void testScenario01_GetCatalog() {
        AuditCatalogDto catalog = auditService.getCatalog();
        assertNotNull(catalog);
        assertEquals(30, catalog.getPhase());
        assertNotNull(catalog.getModule());
        assertEquals(134, catalog.getModule().get("id"));

        @SuppressWarnings("unchecked")
        List<Object> invariants = (List<Object>) catalog.getGovernance().get("invariants");
        assertEquals(8, invariants.size());
    }

    @Test
    @DisplayName("Scenario 02: recordEvent derives deterministic hash and assigns sequential sequence (INV-AUD-02, INV-AUD-03)")
    void testScenario02_RecordEvent() {
        AuditChainPartitionEntity partition = AuditChainPartitionEntity.builder()
                .partitionKey("GLOBAL")
                .currentSequence(5L)
                .latestHash("prev-hash-5")
                .build();
        when(partitionRepository.findByPartitionKeyWithLock("GLOBAL")).thenReturn(Optional.of(partition));
        when(eventRepository.save(any(AuditPlatformEventEntity.class))).thenAnswer(i -> i.getArgument(0));

        RecordAuditEventRequest req = RecordAuditEventRequest.builder()
                .eventType("USER_LOGIN")
                .eventCategory("AUTHENTICATION")
                .actorEmail("admin@acme.corp")
                .targetResourceType("USER")
                .targetResourceId("USR-101")
                .action("LOGIN")
                .outcome("SUCCESS")
                .chainPartitionKey("GLOBAL")
                .build();

        AuditEventDto dto = auditService.recordEvent(req, "admin@acme.corp", "ROLE_ADMIN");

        assertNotNull(dto);
        assertEquals(6L, dto.getChainSequence());
        assertEquals("prev-hash-5", dto.getPreviousRecordHash());
        assertNotNull(dto.getIntegrityHash());
        assertEquals(64, dto.getIntegrityHash().length());
        verify(partitionRepository).save(partition);
        assertEquals(6L, partition.getCurrentSequence());
    }

    @Test
    void recordEventUsesRequestCorrelationAndRejectsUnserializableMetadata() {
        AuditChainPartitionEntity partition = AuditChainPartitionEntity.builder()
                .partitionKey("GLOBAL").currentSequence(0L)
                .latestHash("0000000000000000000000000000000000000000000000000000000000000000").build();
        when(partitionRepository.findByPartitionKeyWithLock("GLOBAL")).thenReturn(Optional.of(partition));
        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        try {
            CorrelationContext.setCorrelationId("audit-correlation");
            AuditEventDto event = auditService.recordEvent(
                    RecordAuditEventRequest.builder().eventType("IAM_ROLE_ASSIGNED").build(),
                    "admin@example.test", "ROLE_ADMIN");
            assertEquals("audit-correlation", event.getCorrelationId());
        } finally {
            CorrelationContext.clear();
        }

        assertThrows(BusinessException.class, () -> auditService.recordEvent(
                RecordAuditEventRequest.builder().eventType("IAM_ROLE_ASSIGNED")
                        .metadata(Map.of("invalid", new Object())).build(),
                "admin@example.test", "ROLE_ADMIN"));
        verify(eventRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Scenario 03: getSummary aggregates platform-wide and category metrics")
    void testScenario03_GetSummary() {
        when(eventRepository.count()).thenReturn(1500L);
        when(eventRepository.countEventsSince(any(Instant.class))).thenReturn(230L);
        when(evidenceRepository.count()).thenReturn(45L);
        when(legalHoldRepository.findByStatus("ACTIVE")).thenReturn(List.of(AuditLegalHoldEntity.builder().build()));
        when(retentionPolicyRepository.count()).thenReturn(5L);
        when(checkpointRepository.count()).thenReturn(12L);
        when(reportRepository.count()).thenReturn(8L);

        AuditChainPartitionEntity globalPart = AuditChainPartitionEntity.builder()
                .partitionKey("GLOBAL")
                .currentSequence(1500L)
                .latestHash("latest-hash-abc")
                .build();
        when(partitionRepository.findByPartitionKey("GLOBAL")).thenReturn(Optional.of(globalPart));

        AuditSummaryDto summary = auditService.getSummary("GLOBAL");

        assertNotNull(summary);
        assertEquals(1500L, summary.getTotalEvents());
        assertEquals(230L, summary.getEventsLast24h());
        assertEquals(1L, summary.getActiveLegalHolds());
        assertEquals("latest-hash-abc", summary.getGlobalLatestHash());
        assertEquals("UNVERIFIED", summary.getGlobalChainStatus());
    }

    @Test
    @DisplayName("Scenario 04: searchEvents returns paginated audit events")
    void testScenario04_SearchEvents() {
        AuditPlatformEventEntity evt = AuditPlatformEventEntity.builder()
                .eventId("EVT-100")
                .eventCategory("AUTHENTICATION")
                .actorEmail("user@example.com")
                .recordedAt(Instant.now())
                .build();
        Page<AuditPlatformEventEntity> page = new PageImpl<>(List.of(evt));
        when(eventRepository.searchEvents(any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        SearchAuditEventsRequest req = SearchAuditEventsRequest.builder()
                .category("AUTHENTICATION")
                .page(0)
                .size(10)
                .build();

        AuditEventPageResponse response = auditService.searchEvents(req);

        assertNotNull(response);
        assertEquals(1, response.getContent().size());
        assertEquals("EVT-100", response.getContent().getFirst().getEventId());
    }

    @Test
    @DisplayName("Scenario 05: verifyIntegrity returns VERIFIED on intact sequential chain (INV-AUD-02)")
    void testScenario05_VerifyIntegrity_Success() {
        AuditChainPartitionEntity part = AuditChainPartitionEntity.builder()
                .partitionKey("GLOBAL").currentSequence(0L).latestHash("0000000000000000000000000000000000000000000000000000000000000000").build();
        when(partitionRepository.findByPartitionKeyWithLock("GLOBAL")).thenReturn(Optional.of(part));
        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AuditEventDto recorded1 = auditService.recordEvent(
                RecordAuditEventRequest.builder().eventType("INIT").chainPartitionKey("GLOBAL").build(),
                "sys@corp", "ROLE_ADMIN");

        AuditPlatformEventEntity evt1 = AuditPlatformEventEntity.builder()
                .eventId(recorded1.getEventId())
                .eventType(recorded1.getEventType())
                .eventCategory(recorded1.getEventCategory())
                .schemaVersion(recorded1.getSchemaVersion())
                .eventTimestamp(recorded1.getEventTimestamp())
                .actorEmail(recorded1.getActorEmail())
                .companyScope(recorded1.getCompanyScope())
                .targetResourceType(recorded1.getTargetResourceType())
                .targetResourceId(recorded1.getTargetResourceId())
                .action(recorded1.getAction())
                .outcome(recorded1.getOutcome())
                .metadataJson(recorded1.getMetadataJson())
                .chainPartitionKey(recorded1.getChainPartitionKey())
                .chainSequence(recorded1.getChainSequence())
                .previousRecordHash(recorded1.getPreviousRecordHash())
                .integrityHash(recorded1.getIntegrityHash())
                .build();

        when(eventRepository.findByChainPartitionKeyOrderByChainSequenceAsc("GLOBAL")).thenReturn(List.of(evt1));
        when(partitionRepository.findByPartitionKey("GLOBAL")).thenReturn(Optional.of(part));

        IntegrityVerificationResultDto result = auditService.verifyIntegrity(
                IntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), "admin@corp");

        assertNotNull(result);
        assertEquals("VERIFIED", result.getStatus());
        assertEquals(1, result.getRecordsChecked());

        part.setCurrentSequence(2L);
        assertEquals("TAMPER_DETECTED", auditService.verifyIntegrity(
                IntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), "admin@corp").getStatus());
    }

    @Test
    void nonEmptyPartitionWithMissingEventsFailsIntegrityVerification() {
        AuditChainPartitionEntity partition = AuditChainPartitionEntity.builder()
                .partitionKey("GLOBAL").currentSequence(1L).latestHash("stored-hash").build();
        when(partitionRepository.findByPartitionKey("GLOBAL")).thenReturn(Optional.of(partition));
        when(eventRepository.findByChainPartitionKeyOrderByChainSequenceAsc("GLOBAL")).thenReturn(List.of());

        IntegrityVerificationResultDto result = auditService.verifyIntegrity(
                IntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), "auditor@corp");

        assertEquals("TAMPER_DETECTED", result.getStatus());
        assertTrue(result.getMismatchDetails().contains("missing"));
    }

    @Test
    void fullChainMissingGenesisFailsIntegrityVerification() {
        AuditPlatformEventEntity event = AuditPlatformEventEntity.builder()
                .eventId("EVT-2").chainPartitionKey("GLOBAL").chainSequence(2L)
                .previousRecordHash("previous-hash").build();
        when(eventRepository.findByChainPartitionKeyOrderByChainSequenceAsc("GLOBAL"))
                .thenReturn(List.of(event));

        IntegrityVerificationResultDto result = auditService.verifyIntegrity(
                IntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), "auditor@corp");

        assertEquals("TAMPER_DETECTED", result.getStatus());
        assertTrue(result.getMismatchDetails().contains("genesis"));
    }

    @Test
    @DisplayName("Scenario 06: verifyIntegrity detects sequence gap and returns TAMPER_DETECTED (INV-AUD-03)")
    void testScenario06_VerifyIntegrity_SequenceGap() {
        AuditChainPartitionEntity part = AuditChainPartitionEntity.builder()
                .partitionKey("GLOBAL").currentSequence(0L).latestHash("0000000000000000000000000000000000000000000000000000000000000000").build();
        when(partitionRepository.findByPartitionKeyWithLock("GLOBAL")).thenReturn(Optional.of(part));
        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AuditEventDto recorded1 = auditService.recordEvent(
                RecordAuditEventRequest.builder().eventType("EVT1").chainPartitionKey("GLOBAL").build(),
                "sys@corp", "ROLE_ADMIN");

        AuditPlatformEventEntity evt1 = AuditPlatformEventEntity.builder()
                .eventId(recorded1.getEventId())
                .eventType(recorded1.getEventType())
                .schemaVersion(recorded1.getSchemaVersion())
                .eventTimestamp(recorded1.getEventTimestamp())
                .actorEmail(recorded1.getActorEmail())
                .companyScope(recorded1.getCompanyScope())
                .targetResourceType(recorded1.getTargetResourceType())
                .targetResourceId(recorded1.getTargetResourceId())
                .action(recorded1.getAction())
                .outcome(recorded1.getOutcome())
                .metadataJson(recorded1.getMetadataJson())
                .chainPartitionKey(recorded1.getChainPartitionKey())
                .chainSequence(recorded1.getChainSequence())
                .previousRecordHash(recorded1.getPreviousRecordHash())
                .integrityHash(recorded1.getIntegrityHash())
                .build();

        AuditPlatformEventEntity evt3 = AuditPlatformEventEntity.builder()
                .eventId("EVT-03")
                .chainSequence(3L) // Missing sequence 2!
                .chainPartitionKey("GLOBAL")
                .previousRecordHash(recorded1.getIntegrityHash())
                .integrityHash("hash3")
                .build();

        when(eventRepository.findByChainPartitionKeyOrderByChainSequenceAsc("GLOBAL")).thenReturn(List.of(evt1, evt3));

        IntegrityVerificationResultDto result = auditService.verifyIntegrity(
                IntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), "auditor@corp");

        assertNotNull(result);
        assertEquals("TAMPER_DETECTED", result.getStatus());
        assertTrue(result.getMismatchDetails().contains("Sequence gap"));
    }

    @Test
    @DisplayName("Scenario 07: verifyIntegrity detects broken previous hash link (INV-AUD-02)")
    void testScenario07_VerifyIntegrity_BrokenPreviousHash() {
        AuditChainPartitionEntity part = AuditChainPartitionEntity.builder()
                .partitionKey("GLOBAL").currentSequence(0L).latestHash("0000000000000000000000000000000000000000000000000000000000000000").build();
        when(partitionRepository.findByPartitionKeyWithLock("GLOBAL")).thenReturn(Optional.of(part));
        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AuditEventDto recorded1 = auditService.recordEvent(
                RecordAuditEventRequest.builder().eventType("EVT1").chainPartitionKey("GLOBAL").build(),
                "sys@corp", "ROLE_ADMIN");

        AuditPlatformEventEntity evt1 = AuditPlatformEventEntity.builder()
                .eventId(recorded1.getEventId())
                .eventType(recorded1.getEventType())
                .schemaVersion(recorded1.getSchemaVersion())
                .eventTimestamp(recorded1.getEventTimestamp())
                .actorEmail(recorded1.getActorEmail())
                .companyScope(recorded1.getCompanyScope())
                .targetResourceType(recorded1.getTargetResourceType())
                .targetResourceId(recorded1.getTargetResourceId())
                .action(recorded1.getAction())
                .outcome(recorded1.getOutcome())
                .metadataJson(recorded1.getMetadataJson())
                .chainPartitionKey(recorded1.getChainPartitionKey())
                .chainSequence(recorded1.getChainSequence())
                .previousRecordHash(recorded1.getPreviousRecordHash())
                .integrityHash(recorded1.getIntegrityHash())
                .build();

        AuditPlatformEventEntity evt2 = AuditPlatformEventEntity.builder()
                .eventId("EVT-02")
                .chainSequence(2L)
                .chainPartitionKey("GLOBAL")
                .previousRecordHash("broken-hash-link") // broken!
                .integrityHash("hash2")
                .build();

        when(eventRepository.findByChainPartitionKeyOrderByChainSequenceAsc("GLOBAL")).thenReturn(List.of(evt1, evt2));

        IntegrityVerificationResultDto result = auditService.verifyIntegrity(
                IntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), "auditor@corp");

        assertNotNull(result);
        assertEquals("TAMPER_DETECTED", result.getStatus());
        assertTrue(result.getMismatchDetails().contains("Previous hash mismatch"));
    }

    @Test
    @DisplayName("Scenario 08: verifyIntegrity detects payload alteration post-sealing (INV-AUD-02)")
    void testScenario08_VerifyIntegrity_TamperedPayload() {
        AuditPlatformEventEntity evt1 = AuditPlatformEventEntity.builder()
                .eventId("EVT-01").eventType("LOGIN").chainSequence(1L).chainPartitionKey("GLOBAL")
                .eventTimestamp(Instant.now())
                .previousRecordHash("0000000000000000000000000000000000000000000000000000000000000000")
                .integrityHash("forged-hash-value-123456789012345678901234567890123456789012345678")
                .build();

        when(eventRepository.findByChainPartitionKeyOrderByChainSequenceAsc("GLOBAL")).thenReturn(List.of(evt1));

        IntegrityVerificationResultDto result = auditService.verifyIntegrity(
                IntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), "auditor@corp");

        assertNotNull(result);
        assertEquals("TAMPER_DETECTED", result.getStatus());
        assertTrue(result.getMismatchDetails().contains("Cryptographic integrity mismatch"));
    }

    @Test
    @DisplayName("Scenario 09: createCheckpoint anchors highest sequence and hash (INV-AUD-02)")
    void testScenario09_CreateCheckpoint() {
        AuditChainPartitionEntity partition = AuditChainPartitionEntity.builder()
                .partitionKey("GLOBAL")
                .currentSequence(42L)
                .latestHash("checkpoint-hash-42")
                .build();
        when(partitionRepository.findByPartitionKey("GLOBAL")).thenReturn(Optional.of(partition));
        when(checkpointRepository.save(any(AuditIntegrityCheckpointEntity.class))).thenAnswer(i -> i.getArgument(0));

        CreateCheckpointRequest req = CreateCheckpointRequest.builder()
                .partitionKey("GLOBAL")
                .notes("End-of-day checkpoint")
                .build();

        CheckpointDto dto = auditService.createCheckpoint(req, "admin@corp", "ROLE_ADMIN");

        assertNotNull(dto);
        assertEquals(42L, dto.getHighestSequence());
        assertEquals("checkpoint-hash-42", dto.getIntegrityHash());
        assertEquals("VERIFIED", dto.getVerificationStatus());
    }

    @Test
    @DisplayName("Scenario 10: registerEvidence persists artifact and calculates SHA-256 content hash (INV-AUD-05)")
    void testScenario10_RegisterEvidence() {
        when(evidenceRepository.save(any(AuditEvidenceEntity.class))).thenAnswer(i -> i.getArgument(0));

        RegisterEvidenceRequest req = RegisterEvidenceRequest.builder()
                .title("Q3 SOC2 Security Assessment")
                .evidenceType("TEST_RESULTS")
                .evidenceFormat("JSON")
                .contentPayload("{\"result\": \"PASSED\", \"score\": 98.5}")
                .build();

        EvidenceDto dto = auditService.registerEvidence(req, "secops@corp", "ROLE_ADMIN");

        assertNotNull(dto);
        assertEquals("CREATED", dto.getLifecycleStatus());
        assertEquals(64, dto.getContentHash().length());
        assertEquals("VALID", dto.getVerificationStatus());
    }

    @Test
    @DisplayName("Scenario 11: verifyEvidenceContent validates recorded checksum against payload (INV-AUD-05)")
    void testScenario11_VerifyEvidenceContent() {
        when(evidenceRepository.save(any(AuditEvidenceEntity.class))).thenAnswer(i -> i.getArgument(0));

        RegisterEvidenceRequest req = RegisterEvidenceRequest.builder()
                .title("Valid Artifact")
                .evidenceType("TEST_RESULTS")
                .evidenceFormat("JSON")
                .contentPayload("{\"status\": \"OK\"}")
                .build();
        EvidenceDto registered = auditService.registerEvidence(req, "sec@corp", "ROLE_ADMIN");

        AuditEvidenceEntity validEvidence = AuditEvidenceEntity.builder()
                .evidenceId(registered.getEvidenceId())
                .title(registered.getTitle())
                .contentPayload(registered.getContentPayload())
                .contentHash(registered.getContentHash())
                .build();
        when(evidenceRepository.findByEvidenceId(registered.getEvidenceId())).thenReturn(Optional.of(validEvidence));

        EvidenceVerificationResultDto res = auditService.verifyEvidenceContent(registered.getEvidenceId(), "auditor@corp");

        assertNotNull(res);
        assertTrue(res.isValid());
        assertEquals("VALID", res.getVerificationStatus());
    }

    @Test
    @DisplayName("Scenario 12: createRetentionPolicy creates policy in PROPOSED status (INV-AUD-07)")
    void testScenario12_CreateRetentionPolicy() {
        when(retentionPolicyRepository.save(any(AuditRetentionPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

        CreateRetentionPolicyRequest req = CreateRetentionPolicyRequest.builder()
                .policyName("Vendor Log Retention")
                .recordCategory("DATA_ACCESS")
                .retentionDurationDays(180)
                .postRetentionAction("ARCHIVE")
                .build();

        RetentionPolicyDto dto = auditService.createRetentionPolicy(req, "policy-admin@corp", "ROLE_ADMIN");

        assertNotNull(dto);
        assertEquals("PROPOSED", dto.getApprovalStatus());
        assertTrue(dto.isActive());
    }

    @Test
    @DisplayName("Scenario 13: approveRetentionPolicy transitions status to APPROVED")
    void testScenario13_ApproveRetentionPolicy() {
        AuditRetentionPolicyEntity policy = AuditRetentionPolicyEntity.builder()
                .policyId("POL-01")
                .approvalStatus("PROPOSED")
                .build();
        when(retentionPolicyRepository.findByPolicyId("POL-01")).thenReturn(Optional.of(policy));
        when(retentionPolicyRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        RetentionPolicyDto dto = auditService.approveRetentionPolicy("POL-01", "ciso@corp", "ROLE_ADMIN");

        assertNotNull(dto);
        assertEquals("APPROVED", dto.getApprovalStatus());
    }

    @Test
    @DisplayName("Scenario 14: executeRetention rejects PROPOSED policies with BusinessException (INV-AUD-07)")
    void testScenario14_ExecuteRetention_RejectsProposed() {
        AuditRetentionPolicyEntity policy = AuditRetentionPolicyEntity.builder()
                .policyId("POL-DRAFT")
                .approvalStatus("PROPOSED")
                .build();
        when(retentionPolicyRepository.findByPolicyId("POL-DRAFT")).thenReturn(Optional.of(policy));

        ExecuteRetentionRequest req = ExecuteRetentionRequest.builder()
                .policyId("POL-DRAFT")
                .dryRun(true)
                .build();

        assertThrows(BusinessException.class, () ->
                auditService.executeRetention(req, "admin@corp", "ROLE_ADMIN"));
    }

    @Test
    @DisplayName("Scenario 15: executeRetention respects active legal holds (INV-AUD-06)")
    void testScenario15_ExecuteRetention_LegalHoldOverride() {
        AuditRetentionPolicyEntity policy = AuditRetentionPolicyEntity.builder()
                .policyId("POL-APPROVED")
                .recordCategory("SECURITY_INCIDENT")
                .retentionDurationDays(365)
                .approvalStatus("APPROVED")
                .build();
        when(retentionPolicyRepository.findByPolicyId("POL-APPROVED")).thenReturn(Optional.of(policy));

        AuditPlatformEventEntity event = AuditPlatformEventEntity.builder()
                .eventId("EVT-SEC-99")
                .eventCategory("SECURITY_INCIDENT")
                .companyScope("GLOBAL")
                .build();
        Page<AuditPlatformEventEntity> page = new PageImpl<>(List.of(event));
        when(eventRepository.searchEvents(any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        // Active legal hold on category SECURITY_INCIDENT
        AuditLegalHoldEntity hold = AuditLegalHoldEntity.builder()
                .holdId("HLD-01")
                .targetScopeType("CATEGORY")
                .targetScopeId("SECURITY_INCIDENT")
                .status("ACTIVE")
                .build();
        when(legalHoldRepository.findByStatus("ACTIVE")).thenReturn(List.of(hold));
        when(retentionRunRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ExecuteRetentionRequest req = ExecuteRetentionRequest.builder()
                .policyId("POL-APPROVED")
                .dryRun(true)
                .build();

        RetentionRunDto run = auditService.executeRetention(req, "admin@corp", "ROLE_ADMIN");

        assertNotNull(run);
        assertEquals(1, run.getEvaluatedCount());
        assertEquals(1, run.getHeldCount()); // Held by legal hold!
        assertEquals(0, run.getEligibleCount());
    }

    @Test
    @DisplayName("Scenario 16: generateComplianceReport creates report with cryptographic checksum (INV-AUD-08)")
    void testScenario16_GenerateComplianceReport() {
        AuditPlatformEventEntity evt = AuditPlatformEventEntity.builder().eventId("EVT-1").build();
        when(eventRepository.searchEvents(any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(evt)));
        when(reportRepository.save(any(AuditComplianceReportEntity.class))).thenAnswer(i -> i.getArgument(0));

        GenerateComplianceReportRequest req = GenerateComplianceReportRequest.builder()
                .reportType("AUDIT_ACTIVITY")
                .title("Monthly Activity Report")
                .reportingPeriodStart(Instant.now().minus(30, ChronoUnit.DAYS))
                .reportingPeriodEnd(Instant.now())
                .build();

        ComplianceReportDto dto = auditService.generateComplianceReport(req, "compliance@corp", "ROLE_ADMIN");

        assertNotNull(dto);
        assertEquals("COMPLETE", dto.getCompletenessStatus());
        assertEquals(1, dto.getTotalEventsAnalyzed());
        assertEquals(64, dto.getContentHash().length());
    }

    @Test
    @DisplayName("Scenario 17: sanitizeCsvCell neutralizes formula injection characters (INV-AUD-08)")
    void testScenario17_SanitizeCsvCell() {
        assertEquals("'=1+1", auditService.sanitizeCsvCell("=1+1"));
        assertEquals("'+cmd|' /C calc'!A0", auditService.sanitizeCsvCell("+cmd|' /C calc'!A0"));
        assertEquals("'-2+3", auditService.sanitizeCsvCell("-2+3"));
        assertEquals("'@SUM(A1:A10)", auditService.sanitizeCsvCell("@SUM(A1:A10)"));
        assertEquals("Normal text", auditService.sanitizeCsvCell("Normal text"));
    }

    @Test
    @DisplayName("Scenario 18: Auditor Zero-Mutation Guard rejects mutations for ROLE_SUPPORT_AUDITOR (INV-AUD-04)")
    void testScenario18_AuditorZeroMutationGuard_SupportAuditor() {
        RecordAuditEventRequest req = RecordAuditEventRequest.builder().eventType("TEST").build();
        assertThrows(SecurityException.class, () ->
                auditService.recordEvent(req, "auditor@corp", "ROLE_SUPPORT_AUDITOR"));

        CreateRetentionPolicyRequest polReq = CreateRetentionPolicyRequest.builder().policyName("P").retentionDurationDays(30).build();
        assertThrows(SecurityException.class, () ->
                auditService.createRetentionPolicy(polReq, "auditor@corp", "ROLE_SUPPORT_AUDITOR"));

        CreateLegalHoldRequest holdReq = CreateLegalHoldRequest.builder().holdName("H").reason("R").build();
        assertThrows(SecurityException.class, () ->
                auditService.createLegalHold(holdReq, "auditor@corp", "ROLE_SUPPORT_AUDITOR"));
    }

    @Test
    @DisplayName("Scenario 19: Auditor Zero-Mutation Guard rejects mutations for ROLE_SUPPORT_QUALITY_AUDITOR (INV-AUD-04)")
    void testScenario19_AuditorZeroMutationGuard_QualityAuditor() {
        RegisterEvidenceRequest eviReq = RegisterEvidenceRequest.builder().title("E").contentPayload("{}").build();
        assertThrows(SecurityException.class, () ->
                auditService.registerEvidence(eviReq, "qa-auditor@corp", "ROLE_SUPPORT_QUALITY_AUDITOR"));

        GenerateComplianceReportRequest repReq = GenerateComplianceReportRequest.builder().reportType("AUDIT_ACTIVITY").build();
        assertThrows(SecurityException.class, () ->
                auditService.generateComplianceReport(repReq, "qa-auditor@corp", "ROLE_SUPPORT_QUALITY_AUDITOR"));
    }
}

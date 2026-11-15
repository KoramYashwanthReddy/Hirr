package com.hyrrapp.modules.support.technical;

import com.hyrrapp.modules.support.technical.dto.*;
import com.hyrrapp.modules.support.technical.entity.*;
import com.hyrrapp.modules.support.technical.repository.*;
import com.hyrrapp.modules.support.technical.service.impl.DiagnosticCaseServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DiagnosticCaseServiceTest {

    @Mock
    private SupportDiagnosticCaseRepository caseRepository;

    @Mock
    private SupportDiagnosticInvestigationEntryRepository entryRepository;

    @Mock
    private SupportDiagnosticEvidenceRepository evidenceRepository;

    @Mock
    private SupportDiagnosticCaseRelationshipRepository relationshipRepository;

    @Mock
    private SupportDiagnosticHandoffRepository handoffRepository;

    @Mock
    private SupportDiagnosticCaseActivityRepository activityRepository;

    @Mock
    private SupportTicketService supportTicketService;

    @InjectMocks
    private DiagnosticCaseServiceImpl diagnosticCaseService;

    private SupportDiagnosticCaseEntity sampleCase;

    @BeforeEach
    void setUp() {
        sampleCase = SupportDiagnosticCaseEntity.builder()
                .id(1L)
                .caseId("CASE-TECH-1001")
                .caseReference("TC-2026-00001")
                .ticketReference("TICK-2026-00001")
                .title("Database connection timeout under load")
                .description("HikariCP pool exhausted when 50 concurrent reports run")
                .category("SYSTEM_ERROR")
                .severity("HIGH")
                .priority("P2")
                .status("OPEN")
                .environment("PRODUCTION")
                .reproductionStatus("NOT_ATTEMPTED")
                .reopenCount(0)
                .createdBy("admin-01")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Create Case: Succeeds with valid ticket reference and logs activity")
    void testCreateCase_Success_WithTicketValidation() {
        CreateDiagnosticCaseRequest req = CreateDiagnosticCaseRequest.builder()
                .ticketReference("TICK-2026-00001")
                .title("Database connection timeout under load")
                .description("HikariCP pool exhausted")
                .severity("HIGH")
                .priority("P2")
                .category("SYSTEM_ERROR")
                .environment("PRODUCTION")
                .build();

        TicketDto mockTicket = TicketDto.builder().publicReference("TICK-2026-00001").build();
        when(supportTicketService.findTicketByReference("TICK-2026-00001")).thenReturn(Optional.of(mockTicket));
        when(caseRepository.findByCaseReference(anyString())).thenReturn(Optional.empty());
        when(caseRepository.save(any(SupportDiagnosticCaseEntity.class))).thenAnswer(inv -> {
            SupportDiagnosticCaseEntity entity = inv.getArgument(0);
            entity.setId(10L);
            return entity;
        });

        DiagnosticCaseDto result = diagnosticCaseService.createCase(req, "eng-lead");

        assertNotNull(result);
        assertEquals("Database connection timeout under load", result.getTitle());
        assertTrue(result.getCaseReference().startsWith("TC-"));
        assertEquals("OPEN", result.getStatus());

        verify(activityRepository, atLeastOnce()).save(any(SupportDiagnosticCaseActivityEntity.class));
    }

    @Test
    @DisplayName("Create Case: Throws exception when ticket reference is invalid")
    void testCreateCase_InvalidTicket_ThrowsIllegalArgumentException() {
        CreateDiagnosticCaseRequest req = CreateDiagnosticCaseRequest.builder()
                .ticketReference("TICK-NON-EXISTENT")
                .title("Invalid Ticket Case")
                .description("Some desc")
                .build();

        when(supportTicketService.findTicketByReference("TICK-NON-EXISTENT")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> diagnosticCaseService.createCase(req, "eng-lead"));
    }

    @Test
    @DisplayName("Assign Case: Transitions OPEN case to TRIAGED and logs assignment")
    void testAssignCase_Success_TransitionsOpenToTriaged() {
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(caseRepository.save(any(SupportDiagnosticCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AssignDiagnosticCaseRequest req = AssignDiagnosticCaseRequest.builder()
                .assignedEngineerId("eng-alice")
                .assignedEngineerName("Alice Specialist")
                .owningTeamId("TEAM-TECH")
                .owningTeamName("Technical Support")
                .build();

        DiagnosticCaseDto result = diagnosticCaseService.assignCase("CASE-TECH-1001", req, "lead-01", "Lead Manager", "SUPPORT_LEAD");

        assertNotNull(result);
        assertEquals("eng-alice", result.getAssignedEngineerId());
        assertEquals("TRIAGED", result.getStatus());
        verify(activityRepository).save(any(SupportDiagnosticCaseActivityEntity.class));
    }

    @Test
    @DisplayName("Status Transitions: Valid transition moves status and logs activity")
    void testTransitionStatus_ValidTransitions() {
        sampleCase.setStatus("TRIAGED");
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(caseRepository.save(any(SupportDiagnosticCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        DiagnosticCaseDto result = diagnosticCaseService.transitionStatus(
                "CASE-TECH-1001", "IN_PROGRESS", "Starting investigation", "eng-alice", "Alice", "SUPPORT_ENGINEER");

        assertEquals("IN_PROGRESS", result.getStatus());
        verify(activityRepository).save(any(SupportDiagnosticCaseActivityEntity.class));
    }

    @Test
    @DisplayName("Status Transitions: Illegal status transition throws IllegalStateException")
    void testTransitionStatus_InvalidTransition_ThrowsIllegalStateException() {
        sampleCase.setStatus("OPEN");
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));

        assertThrows(IllegalStateException.class, () -> diagnosticCaseService.transitionStatus(
                "CASE-TECH-1001", "RESOLVED", "Trying to resolve directly without triage", "eng-alice", "Alice", "SUPPORT_ENGINEER"));
    }

    @Test
    @DisplayName("Investigation Notes: Adding note saves entry and transitions OPEN to IN_PROGRESS")
    void testAddInvestigationEntry_Success() {
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(entryRepository.save(any(SupportDiagnosticInvestigationEntryEntity.class))).thenAnswer(inv -> {
            SupportDiagnosticInvestigationEntryEntity e = inv.getArgument(0);
            e.setId(5L);
            return e;
        });

        CreateInvestigationEntryRequest req = CreateInvestigationEntryRequest.builder()
                .entryType("OBSERVATION")
                .summary("Observed TCP reset on socket read")
                .details("Wireshark dump indicates upstream proxy sent RST packet")
                .visibility("INTERNAL_ONLY")
                .build();

        InvestigationEntryDto result = diagnosticCaseService.addInvestigationEntry("CASE-TECH-1001", req, "eng-alice", "Alice");

        assertNotNull(result);
        assertEquals("OBSERVATION", result.getEntryType());
        assertEquals("Observed TCP reset on socket read", result.getSummary());
        assertEquals("IN_PROGRESS", sampleCase.getStatus());
        verify(entryRepository).save(any(SupportDiagnosticInvestigationEntryEntity.class));
        verify(activityRepository).save(any(SupportDiagnosticCaseActivityEntity.class));
    }

    @Test
    @DisplayName("Evidence: Adding technical evidence saves payload and marks sensitivity")
    void testAddEvidence_Success() {
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(evidenceRepository.save(any(SupportDiagnosticEvidenceEntity.class))).thenAnswer(inv -> {
            SupportDiagnosticEvidenceEntity e = inv.getArgument(0);
            e.setId(7L);
            return e;
        });

        AddEvidenceReferenceRequest req = AddEvidenceReferenceRequest.builder()
                .evidenceType("LOG_SNIPPET")
                .title("Hikari pool exhaustion trace")
                .contentPayload("Connection timeout: 30000ms reached waiting for connection")
                .isSensitive(true)
                .build();

        EvidenceReferenceDto result = diagnosticCaseService.addEvidence("CASE-TECH-1001", req, "eng-alice", "Alice");

        assertNotNull(result);
        assertEquals("LOG_SNIPPET", result.getEvidenceType());
        assertTrue(result.getIsSensitive());
        verify(evidenceRepository).save(any(SupportDiagnosticEvidenceEntity.class));
    }

    @Test
    @DisplayName("Case Relationships: Linking cases succeeds with valid target")
    void testAddRelationship_Success() {
        SupportDiagnosticCaseEntity targetCase = SupportDiagnosticCaseEntity.builder()
                .id(2L)
                .caseId("CASE-TECH-1002")
                .caseReference("TC-2026-00002")
                .title("Database proxy failover latency")
                .status("TRIAGED")
                .build();

        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(caseRepository.findByCaseId("CASE-TECH-1002")).thenReturn(Optional.of(targetCase));
        when(relationshipRepository.existsBySourceCaseIdAndTargetCaseIdAndRelationshipType(anyString(), anyString(), anyString())).thenReturn(false);
        when(relationshipRepository.save(any(SupportDiagnosticCaseRelationshipEntity.class))).thenAnswer(inv -> {
            SupportDiagnosticCaseRelationshipEntity r = inv.getArgument(0);
            r.setId(11L);
            return r;
        });

        CreateCaseRelationshipRequest req = CreateCaseRelationshipRequest.builder()
                .targetCaseId("CASE-TECH-1002")
                .relationshipType("RELATED_TO")
                .notes("Both issues began after proxy upgrade")
                .build();

        CaseRelationshipDto result = diagnosticCaseService.addRelationship("CASE-TECH-1001", req, "eng-alice");

        assertNotNull(result);
        assertEquals("RELATED_TO", result.getRelationshipType());
        assertEquals("TC-2026-00001", result.getSourceCaseReference());
        assertEquals("TC-2026-00002", result.getTargetCaseReference());
        verify(relationshipRepository).save(any(SupportDiagnosticCaseRelationshipEntity.class));
    }

    @Test
    @DisplayName("Case Relationships: Self-reference is prohibited")
    void testAddRelationship_SelfReference_ThrowsIllegalArgumentException() {
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));

        CreateCaseRelationshipRequest req = CreateCaseRelationshipRequest.builder()
                .targetCaseId("CASE-TECH-1001")
                .relationshipType("RELATED_TO")
                .build();

        assertThrows(IllegalArgumentException.class, () -> diagnosticCaseService.addRelationship("CASE-TECH-1001", req, "eng-alice"));
    }

    @Test
    @DisplayName("Acyclic Dependency Guard: Prevents cycle when adding BLOCKED_BY")
    void testAddRelationship_CycleDetected_ThrowsIllegalStateException() {
        SupportDiagnosticCaseEntity targetCase = SupportDiagnosticCaseEntity.builder()
                .id(2L)
                .caseId("CASE-TECH-1002")
                .caseReference("TC-2026-00002")
                .title("Target case")
                .build();

        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(caseRepository.findByCaseId("CASE-TECH-1002")).thenReturn(Optional.of(targetCase));
        when(relationshipRepository.existsBySourceCaseIdAndTargetCaseIdAndRelationshipType(anyString(), anyString(), anyString())).thenReturn(false);

        // Simulate target case already blocked by sampleCase
        SupportDiagnosticCaseEntity targetOutgoing = SupportDiagnosticCaseEntity.builder()
                .caseId("CASE-TECH-1001")
                .build();
        SupportDiagnosticCaseRelationshipEntity existingRel = SupportDiagnosticCaseRelationshipEntity.builder()
                .sourceCaseId("CASE-TECH-1002")
                .targetCaseId("CASE-TECH-1001")
                .relationshipType("BLOCKED_BY")
                .build();
        when(relationshipRepository.findBySourceCaseId("CASE-TECH-1002")).thenReturn(List.of(existingRel));

        CreateCaseRelationshipRequest req = CreateCaseRelationshipRequest.builder()
                .targetCaseId("CASE-TECH-1002")
                .relationshipType("BLOCKED_BY")
                .build();

        assertThrows(IllegalStateException.class, () -> diagnosticCaseService.addRelationship("CASE-TECH-1001", req, "eng-alice"));
    }

    @Test
    @DisplayName("Handoffs: Initiate handoff sets WAITING_FOR_INTERNAL_HANDOFF, accepting updates ownership")
    void testHandoffLifecycle_InitiateAndAccept() {
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(handoffRepository.save(any(SupportDiagnosticHandoffEntity.class))).thenAnswer(inv -> {
            SupportDiagnosticHandoffEntity h = inv.getArgument(0);
            h.setId(20L);
            return h;
        });

        InitiateHandoffRequest initReq = InitiateHandoffRequest.builder()
                .toEngineerId("eng-bob")
                .toEngineerName("Bob Specialist")
                .toTeamId("TEAM-DB")
                .toTeamName("Database SRE Team")
                .reason("Requires DBA query execution plan inspection")
                .investigationSummary("Investigated connection pool, now need DB lock traces")
                .build();

        HandoffRecordDto handoffDto = diagnosticCaseService.initiateHandoff("CASE-TECH-1001", initReq, "eng-alice", "Alice");

        assertNotNull(handoffDto);
        assertEquals("PENDING", handoffDto.getStatus());
        assertEquals("WAITING_FOR_INTERNAL_HANDOFF", sampleCase.getStatus());

        // Now simulate accepting the handoff
        SupportDiagnosticHandoffEntity handoffEntity = SupportDiagnosticHandoffEntity.builder()
                .id(20L)
                .handoffId("HANDOFF-TECH-2001")
                .caseId("CASE-TECH-1001")
                .toEngineerId("eng-bob")
                .toEngineerName("Bob Specialist")
                .toTeamId("TEAM-DB")
                .toTeamName("Database SRE Team")
                .status("PENDING")
                .build();

        when(handoffRepository.findByHandoffId("HANDOFF-TECH-2001")).thenReturn(Optional.of(handoffEntity));

        CompleteHandoffRequest completeReq = CompleteHandoffRequest.builder()
                .action("ACCEPT")
                .responseNotes("Accepting case, investigating DB pg_stat_activity")
                .build();

        HandoffRecordDto acceptedResult = diagnosticCaseService.completeHandoff("HANDOFF-TECH-2001", completeReq, "eng-bob", "Bob Specialist");

        assertEquals("ACCEPTED", acceptedResult.getStatus());
        assertEquals("eng-bob", sampleCase.getAssignedEngineerId());
        assertEquals("IN_PROGRESS", sampleCase.getStatus());
    }

    @Test
    @DisplayName("Resolution Governance: Resolve case sets cause type, notes, timestamp and logs activity")
    void testResolveCase_Success_EnforcesResolutionDocumentation() {
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(caseRepository.save(any(SupportDiagnosticCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResolveDiagnosticCaseRequest req = ResolveDiagnosticCaseRequest.builder()
                .resolutionCauseType("CONFIGURATION_CORRECTION")
                .resolutionSummary("Increased max pool size from 10 to 50")
                .resolutionNotes("Verified pool capacity with JMeter run of 50 concurrent reports. Zero timeouts.")
                .build();

        DiagnosticCaseDto result = diagnosticCaseService.resolveCase("CASE-TECH-1001", req, "eng-alice");

        assertNotNull(result);
        assertEquals("RESOLVED", result.getStatus());
        assertEquals("CONFIGURATION_CORRECTION", result.getResolutionCauseType());
        assertNotNull(result.getResolvedAt());
        verify(entryRepository).save(any(SupportDiagnosticInvestigationEntryEntity.class));
        verify(activityRepository).save(any(SupportDiagnosticCaseActivityEntity.class));
    }

    @Test
    @DisplayName("Resolution Governance: Missing resolution cause type throws IllegalArgumentException")
    void testResolveCase_MissingCauseType_ThrowsIllegalArgumentException() {
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));

        ResolveDiagnosticCaseRequest req = ResolveDiagnosticCaseRequest.builder()
                .resolutionCauseType(null)
                .resolutionNotes("Some notes")
                .build();

        assertThrows(IllegalArgumentException.class, () -> diagnosticCaseService.resolveCase("CASE-TECH-1001", req, "eng-alice"));
    }

    @Test
    @DisplayName("Reopening Governance: Reopen increments reopen count and transitions to IN_PROGRESS")
    void testReopenCase_Success_IncrementsReopenCount() {
        sampleCase.setStatus("RESOLVED");
        sampleCase.setReopenCount(0);
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));
        when(caseRepository.save(any(SupportDiagnosticCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReopenDiagnosticCaseRequest req = ReopenDiagnosticCaseRequest.builder()
                .reason("Customer reports timeout recurred during month-end closing")
                .build();

        DiagnosticCaseDto result = diagnosticCaseService.reopenCase("CASE-TECH-1001", req, "eng-lead");

        assertEquals("IN_PROGRESS", result.getStatus());
        assertEquals(1, result.getReopenCount());
        assertEquals("Customer reports timeout recurred during month-end closing", result.getReopenReason());
        verify(activityRepository).save(any(SupportDiagnosticCaseActivityEntity.class));
    }

    @Test
    @DisplayName("Reopening Governance: Reopening an OPEN case throws IllegalStateException")
    void testReopenCase_NotResolvedOrClosed_ThrowsIllegalStateException() {
        sampleCase.setStatus("OPEN");
        when(caseRepository.findByCaseId("CASE-TECH-1001")).thenReturn(Optional.of(sampleCase));

        ReopenDiagnosticCaseRequest req = ReopenDiagnosticCaseRequest.builder()
                .reason("Trying to reopen")
                .build();

        assertThrows(IllegalStateException.class, () -> diagnosticCaseService.reopenCase("CASE-TECH-1001", req, "eng-lead"));
    }

    @Test
    @DisplayName("Workspace Metrics: Aggregates counts across severities, statuses, and handoffs")
    void testGetWorkspaceMetrics_AggregatesCounts() {
        when(caseRepository.count()).thenReturn(15L);
        when(caseRepository.countByStatus("OPEN")).thenReturn(3L);
        when(caseRepository.countByStatus("TRIAGED")).thenReturn(2L);
        when(caseRepository.countByStatus("IN_PROGRESS")).thenReturn(5L);
        when(caseRepository.countByStatus("WAITING_FOR_INFORMATION")).thenReturn(1L);
        when(caseRepository.countByStatus("WAITING_FOR_INTERNAL_HANDOFF")).thenReturn(1L);
        when(caseRepository.countByStatus("RESOLVED")).thenReturn(2L);
        when(caseRepository.countByStatus("CLOSED")).thenReturn(1L);

        when(caseRepository.countByAssignedEngineerIdAndStatusNotIn(eq("eng-alice"), any())).thenReturn(4L);
        when(handoffRepository.countByToEngineerIdAndStatus(eq("eng-alice"), eq("PENDING"))).thenReturn(1L);
        when(caseRepository.countByAssignedEngineerIdIsNullAndStatusNotIn(any())).thenReturn(2L);
        when(caseRepository.countBySeverityAndStatusNotIn(eq("CRITICAL"), any())).thenReturn(1L);
        when(caseRepository.countBySeverityAndStatusNotIn(eq("HIGH"), any())).thenReturn(3L);
        when(caseRepository.countByPriorityAndStatusNotIn(eq("P1"), any())).thenReturn(1L);
        when(caseRepository.countByPriorityAndStatusNotIn(eq("P2"), any())).thenReturn(2L);
        when(handoffRepository.countByStatus("PENDING")).thenReturn(2L);
        when(caseRepository.findAll()).thenReturn(List.of(sampleCase));

        TechnicalWorkspaceMetricsDto metrics = diagnosticCaseService.getWorkspaceMetrics("eng-alice");

        assertNotNull(metrics);
        assertEquals(15L, metrics.getTotalCases());
        assertEquals(3L, metrics.getOpenCases());
        assertEquals(5L, metrics.getInProgressCases());
        assertEquals(2L, metrics.getWaitingCases());
        assertEquals(4L, metrics.getMyActiveCases());
        assertEquals(1L, metrics.getPendingHandoffsToMe());
        assertEquals(1L, metrics.getCriticalSeverityCases());
        assertEquals(1L, metrics.getP1PriorityCases());
    }
}


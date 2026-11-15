package com.hyrrapp.common.incident;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.incident.dto.*;
import com.hyrrapp.common.incident.entity.*;
import com.hyrrapp.common.incident.repository.*;
import com.hyrrapp.common.incident.service.impl.SecurityIncidentServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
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

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module127IncidentResponseTest {

    @Mock
    private SecurityIncidentRepository incidentRepository;

    @Mock
    private SecurityEventRepository eventRepository;

    @Mock
    private IncidentEventLinkRepository eventLinkRepository;

    @Mock
    private IncidentTimelineRepository timelineRepository;

    @Mock
    private IncidentNoteRepository noteRepository;

    @Mock
    private IncidentEvidenceRepository evidenceRepository;

    @Mock
    private IncidentContainmentActionRepository containmentActionRepository;

    @Mock
    private IncidentRemediationTaskRepository remediationTaskRepository;

    @Mock
    private IncidentBreachAssessmentRepository breachAssessmentRepository;

    @Mock
    private IncidentNotificationRepository notificationRepository;

    @Mock
    private IncidentPostReviewRepository postReviewRepository;

    private SecurityIncidentServiceImpl incidentService;
    private ObjectMapper objectMapper;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        incidentService = new SecurityIncidentServiceImpl(
                incidentRepository,
                eventRepository,
                eventLinkRepository,
                timelineRepository,
                noteRepository,
                evidenceRepository,
                containmentActionRepository,
                remediationTaskRepository,
                breachAssessmentRepository,
                notificationRepository,
                postReviewRepository,
                objectMapper
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.io")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.io")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("Scenario 1: Catalog retrieval & governance schema validation")
    void test01_getCatalog_validatesSchemaAndInvariants() {
        IncidentCatalogDto catalog = incidentService.getCatalog();
        assertNotNull(catalog);
        assertEquals("HirrApp Ultimate Enterprise Support Platform", catalog.getSystem());
        assertEquals(26, catalog.getPhase());
        assertEquals("MODULE-127", catalog.getModule().getCode());
        assertEquals(8, catalog.getGovernance().getInvariants().size());
        assertTrue(catalog.getGovernance().getInvariants().stream().anyMatch(i -> i.getCode().equals("INV-INC-01")));
        assertTrue(catalog.getGovernance().getInvariants().stream().anyMatch(i -> i.getCode().equals("INV-INC-08")));
    }

    @Test
    @DisplayName("Scenario 2: Incident summary calculation with breakdowns")
    void test02_getSummary_calculatesCorrectBreakdowns() {
        SecurityIncidentEntity inc1 = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0001")
                .severity("SEV-1")
                .status("INVESTIGATING")
                .category("AUTHENTICATION_ATTACK")
                .breachStatus("BREACH_SUSPECTED")
                .build();

        SecurityIncidentEntity inc2 = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0002")
                .severity("SEV-3")
                .status("RESOLVED")
                .category("DATA_EXPOSURE")
                .breachStatus("NOT_ASSESSED")
                .build();

        when(incidentRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(inc1, inc2));
        when(containmentActionRepository.findByStatusAndReversedFalse("PENDING")).thenReturn(Collections.emptyList());
        when(eventRepository.count()).thenReturn(150L);
        when(evidenceRepository.count()).thenReturn(12L);

        IncidentSummaryDto summary = incidentService.getSummary(adminPrincipal);
        assertEquals(2, summary.getTotalIncidents());
        assertEquals(1, summary.getActiveIncidents());
        assertEquals(1, summary.getSev1Incidents());
        assertEquals(1, summary.getSuspectedBreaches());
        assertEquals(150L, summary.getTotalEventsObserved());
        assertEquals(12L, summary.getTotalEvidenceCollected());
    }

    @Test
    @DisplayName("Scenario 3: Manual incident intake and initial timeline recording")
    void test03_createIncident_successWithTimelineIntake() {
        CreateIncidentRequest request = CreateIncidentRequest.builder()
                .title("Suspicious Privilege Escalation on Billing Service")
                .description("Unauthorized grant of billing admin role detected")
                .category("PRIVILEGE_ESCALATION")
                .severity("SEV-2")
                .detectionSource("ADMIN_ACTIVITY_MONITOR")
                .assignedOwner("sec-analyst@hyrrapp.io")
                .build();

        when(incidentRepository.save(any(SecurityIncidentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SecurityIncidentDto created = incidentService.createIncident(request, adminPrincipal);
        assertNotNull(created);
        assertNotNull(created.getIncidentReference());
        assertEquals("NEW", created.getStatus());
        assertEquals("SEV-2", created.getSeverity());
        assertEquals("admin@hyrrapp.io", created.getReportedBy());

        verify(timelineRepository, times(1)).save(any(IncidentTimelineEntryEntity.class));
    }

    @Test
    @DisplayName("Scenario 4: Security event correlation increments count and updates last observed")
    void test04_ingestSecurityEvent_correlatesWithExistingIncident() {
        String fp = "fp_test_auth_burst";
        SecurityIncidentEntity openIncident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0005")
                .detectionFingerprint(fp)
                .status("INVESTIGATING")
                .severity("SEV-3")
                .occurrenceCount(5)
                .build();

        when(incidentRepository.findByDetectionFingerprintAndStatusNotIn(eq(fp), anyList()))
                .thenReturn(Optional.of(openIncident));
        when(eventRepository.save(any(SecurityEventEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(incidentRepository.save(any(SecurityIncidentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        IngestSecurityEventRequest request = IngestSecurityEventRequest.builder()
                .eventType("AUTH_LOGIN_FAILED")
                .sourceComponent("AuthService")
                .severity("MEDIUM")
                .detectionFingerprint(fp)
                .autoCorrelate(true)
                .build();

        SecurityEventDto result = incidentService.ingestSecurityEvent(request, adminPrincipal);
        assertNotNull(result);
        assertEquals(6, openIncident.getOccurrenceCount());
        verify(eventLinkRepository, times(1)).save(any(IncidentEventLinkEntity.class));
    }

    @Test
    @DisplayName("Scenario 5: High severity event automatically triggers new security incident")
    void test05_ingestSecurityEvent_criticalSeverityTriggersNewIncident() {
        String fp = "fp_cve_rce_scan";
        when(incidentRepository.findByDetectionFingerprintAndStatusNotIn(eq(fp), anyList()))
                .thenReturn(Optional.empty());
        when(eventRepository.findByDetectionFingerprintOrderByEventTimestampDesc(fp))
                .thenReturn(Collections.emptyList());
        when(eventRepository.save(any(SecurityEventEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(incidentRepository.save(any(SecurityIncidentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        IngestSecurityEventRequest request = IngestSecurityEventRequest.builder()
                .eventType("SUPPLY_CHAIN_CRITICAL_CVE")
                .sourceComponent("SupplyChainScanner")
                .severity("CRITICAL")
                .detectionFingerprint(fp)
                .autoCorrelate(true)
                .build();

        SecurityEventDto result = incidentService.ingestSecurityEvent(request, adminPrincipal);
        assertNotNull(result);
        verify(incidentRepository, times(1)).save(any(SecurityIncidentEntity.class));
        verify(eventLinkRepository, times(1)).save(any(IncidentEventLinkEntity.class));
    }

    @Test
    @DisplayName("Scenario 6: Valid state-machine lifecycle transitions succeed")
    void test06_transitionLifecycle_validTransitionsSucceed() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0010")
                .status("NEW")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0010")).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(SecurityIncidentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // NEW -> TRIAGED
        SecurityIncidentDto triaged = incidentService.transitionLifecycle("SEC-INC-2026-0010",
                TransitionLifecycleRequest.builder().targetStatus("TRIAGED").reason("Initial triage completed").build(), adminPrincipal);
        assertEquals("TRIAGED", triaged.getStatus());

        // TRIAGED -> INVESTIGATING
        SecurityIncidentDto investigating = incidentService.transitionLifecycle("SEC-INC-2026-0010",
                TransitionLifecycleRequest.builder().targetStatus("INVESTIGATING").reason("Lead assigned").build(), adminPrincipal);
        assertEquals("INVESTIGATING", investigating.getStatus());

        // INVESTIGATING -> CONTAINED
        SecurityIncidentDto contained = incidentService.transitionLifecycle("SEC-INC-2026-0010",
                TransitionLifecycleRequest.builder().targetStatus("CONTAINED").reason("Tokens revoked").build(), adminPrincipal);
        assertEquals("CONTAINED", contained.getStatus());
    }

    @Test
    @DisplayName("Scenario 7: Rejection of illegal lifecycle transitions")
    void test07_transitionLifecycle_illegalTransitionsThrowIllegalStateException() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0011")
                .status("NEW")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0011")).thenReturn(Optional.of(incident));

        // NEW -> RESOLVED is illegal
        assertThrows(IllegalStateException.class, () ->
                incidentService.transitionLifecycle("SEC-INC-2026-0011",
                        TransitionLifecycleRequest.builder().targetStatus("RESOLVED").reason("Direct jump").build(), adminPrincipal));
    }

    @Test
    @DisplayName("Scenario 8: Severity triage with recorded justification")
    void test08_triageIncident_updatesSeverityAndConfidenceWithJustification() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0012")
                .status("NEW")
                .severity("SEV-3")
                .confidenceLevel("MEDIUM")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0012")).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(SecurityIncidentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TriageIncidentRequest request = TriageIncidentRequest.builder()
                .severity("SEV-1")
                .confidenceLevel("HIGH")
                .assignedOwner("lead-responder@hyrrapp.io")
                .justification("Scope includes production payment credentials")
                .build();

        SecurityIncidentDto triaged = incidentService.triageIncident("SEC-INC-2026-0012", request, adminPrincipal);
        assertEquals("SEV-1", triaged.getSeverity());
        assertEquals("HIGH", triaged.getConfidenceLevel());
        assertEquals("TRIAGED", triaged.getStatus());
        assertEquals("lead-responder@hyrrapp.io", triaged.getAssignedOwner());
    }

    @Test
    @DisplayName("Scenario 9: False positive triage closes incident with explanation")
    void test09_triageIncident_falsePositiveClosesIncident() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0013")
                .status("NEW")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0013")).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(SecurityIncidentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TriageIncidentRequest request = TriageIncidentRequest.builder()
                .markFalsePositive(true)
                .justification("Authorized penetration test exercise")
                .build();

        SecurityIncidentDto closed = incidentService.triageIncident("SEC-INC-2026-0013", request, adminPrincipal);
        assertEquals("CLOSED", closed.getStatus());
        assertTrue(closed.getClosureReason().contains("Authorized penetration test"));
    }

    @Test
    @DisplayName("Scenario 10: Investigation notes recorded with category and author")
    void test10_addNote_recordsStructuredInvestigationNote() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0014")
                .status("INVESTIGATING")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0014")).thenReturn(Optional.of(incident));
        when(noteRepository.save(any(IncidentNoteEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AddIncidentNoteRequest req = AddIncidentNoteRequest.builder()
                .content("Attacker IP correlates with known tor exit node")
                .noteCategory("CONFIRMED_FINDING")
                .build();

        IncidentNoteDto note = incidentService.addNote("SEC-INC-2026-0014", req, adminPrincipal);
        assertNotNull(note);
        assertEquals("CONFIRMED_FINDING", note.getNoteCategory());
        assertEquals("admin@hyrrapp.io", note.getAuthor());
    }

    @Test
    @DisplayName("Scenario 11: Cryptographic forensic evidence computed with 64-character SHA-256")
    void test11_attachEvidence_calculatesSha256ChecksumAndVerifiesIntegrity() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0015")
                .status("INVESTIGATING")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0015")).thenReturn(Optional.of(incident));
        when(evidenceRepository.save(any(IncidentEvidenceEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AttachEvidenceRequest req = AttachEvidenceRequest.builder()
                .evidenceType("AUDIT_LOG_SNAPSHOT")
                .source("AuthGateway")
                .description("Captured TLS connection metadata")
                .payloadContent("sample-forensic-payload-12345")
                .build();

        IncidentEvidenceDto evidence = incidentService.attachEvidence("SEC-INC-2026-0015", req, adminPrincipal);
        assertNotNull(evidence);
        assertEquals(64, evidence.getSha256Digest().length());
        assertEquals("VERIFIED", evidence.getIntegrityStatus());
    }

    @Test
    @DisplayName("Scenario 12: Safe containment execution and reversal pathway")
    void test12_executeContainment_andReverseContainment() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0016")
                .status("INVESTIGATING")
                .containmentStatus("NONE")
                .build();

        IncidentContainmentActionEntity actionEntity = IncidentContainmentActionEntity.builder()
                .actionId("ACT-TEST-001")
                .incidentReference("SEC-INC-2026-0016")
                .actionType("REVOKE_USER_SESSIONS")
                .targetType("USER_EMAIL")
                .targetIdentifier("compromised@user.com")
                .status("COMPLETED")
                .reversed(false)
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0016")).thenReturn(Optional.of(incident));
        when(containmentActionRepository.save(any(IncidentContainmentActionEntity.class))).thenReturn(actionEntity);
        when(containmentActionRepository.findByActionId("ACT-TEST-001")).thenReturn(Optional.of(actionEntity));

        ExecuteContainmentRequest req = ExecuteContainmentRequest.builder()
                .actionType("REVOKE_USER_SESSIONS")
                .targetType("USER_EMAIL")
                .targetIdentifier("compromised@user.com")
                .reason("Active token misuse observed")
                .build();

        IncidentContainmentActionDto executed = incidentService.executeContainment("SEC-INC-2026-0016", req, adminPrincipal);
        assertEquals("COMPLETED", executed.getStatus());
        assertEquals("CONTAINED", incident.getContainmentStatus());

        // Reverse containment
        IncidentContainmentActionDto reversed = incidentService.reverseContainment("SEC-INC-2026-0016", "ACT-TEST-001", adminPrincipal);
        assertTrue(reversed.getReversed());
        assertEquals("REVERSED", incident.getContainmentStatus());
    }

    @Test
    @DisplayName("Scenario 13: Remediation task creation and verification workflow")
    void test13_remediationTaskLifecycle_creationAndVerification() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0017")
                .status("CONTAINED")
                .remediationStatus("NOT_STARTED")
                .build();

        IncidentRemediationTaskEntity task = IncidentRemediationTaskEntity.builder()
                .taskId("REM-TASK-001")
                .incidentReference("SEC-INC-2026-0017")
                .title("Rotate database connection credentials")
                .status("OPEN")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0017")).thenReturn(Optional.of(incident));
        when(remediationTaskRepository.save(any(IncidentRemediationTaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(remediationTaskRepository.findByTaskId("REM-TASK-001")).thenReturn(Optional.of(task));
        when(remediationTaskRepository.countByIncidentReferenceAndStatus("SEC-INC-2026-0017", "OPEN")).thenReturn(0L);

        CreateRemediationTaskRequest req = CreateRemediationTaskRequest.builder()
                .title("Rotate database connection credentials")
                .assignedOwner("dba-team@hyrrapp.io")
                .build();

        IncidentRemediationTaskDto created = incidentService.createRemediationTask("SEC-INC-2026-0017", req, adminPrincipal);
        assertEquals("OPEN", created.getStatus());
        assertEquals("IN_PROGRESS", incident.getRemediationStatus());

        IncidentRemediationTaskDto verified = incidentService.verifyRemediationTask("SEC-INC-2026-0017", "REM-TASK-001", "Secrets vault rotation verified", adminPrincipal);
        assertEquals("VERIFIED", verified.getStatus());
        assertEquals("VERIFIED", incident.getRemediationStatus());
    }

    @Test
    @DisplayName("Scenario 14: Data breach impact assessment update and notification decision approval")
    void test14_breachAssessmentAndUpdate() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0018")
                .status("INVESTIGATING")
                .breachStatus("NOT_ASSESSED")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0018")).thenReturn(Optional.of(incident));
        when(breachAssessmentRepository.findByIncidentReference("SEC-INC-2026-0018")).thenReturn(Optional.empty());
        when(breachAssessmentRepository.save(any(IncidentBreachAssessmentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateBreachAssessmentRequest req = UpdateBreachAssessmentRequest.builder()
                .breachStatus("BREACH_SUSPECTED")
                .affectedDataCategories("PII, RESUMES")
                .estimatedAccountsAffected(120)
                .exfiltrationConfirmed(false)
                .exposureMechanism("S3 bucket public read policy misconfiguration")
                .build();

        IncidentBreachAssessmentDto updated = incidentService.updateBreachAssessment("SEC-INC-2026-0018", req, adminPrincipal);
        assertEquals("BREACH_SUSPECTED", updated.getBreachStatus());
        assertEquals(120, updated.getEstimatedAccountsAffected());
        assertEquals("BREACH_SUSPECTED", incident.getBreachStatus());
    }

    @Test
    @DisplayName("Scenario 15: Mandatory 6-point recovery verification criteria, closure and reopening")
    void test15_recoveryVerification_andFormalClosure() {
        SecurityIncidentEntity incident = SecurityIncidentEntity.builder()
                .incidentReference("SEC-INC-2026-0019")
                .status("INVESTIGATING")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-0019")).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(SecurityIncidentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Checklist fails if any item false
        VerifyRecoveryRequest incomplete = VerifyRecoveryRequest.builder()
                .threatContained(true)
                .vulnerabilitiesMitigated(true)
                .credentialsAddressed(false) // missing
                .permissionsReviewed(true)
                .cleanupCompleted(true)
                .monitoringActive(true)
                .build();

        assertThrows(IllegalStateException.class, () ->
                incidentService.verifyRecovery("SEC-INC-2026-0019", incomplete, adminPrincipal));

        // Complete checklist succeeds and sets RESOLVED
        VerifyRecoveryRequest complete = VerifyRecoveryRequest.builder()
                .threatContained(true)
                .vulnerabilitiesMitigated(true)
                .credentialsAddressed(true)
                .permissionsReviewed(true)
                .cleanupCompleted(true)
                .monitoringActive(true)
                .remainingRisks("None")
                .build();

        SecurityIncidentDto resolved = incidentService.verifyRecovery("SEC-INC-2026-0019", complete, adminPrincipal);
        assertEquals("RESOLVED", resolved.getStatus());

        // Close incident
        CloseIncidentRequest closeReq = CloseIncidentRequest.builder()
                .closureReason("Remediation verified and monitoring stable")
                .resolutionSummary("Credentials rotated, threat eradicated")
                .build();

        SecurityIncidentDto closed = incidentService.closeIncident("SEC-INC-2026-0019", closeReq, adminPrincipal);
        assertEquals("CLOSED", closed.getStatus());

        // Reopen incident
        ReopenIncidentRequest reopenReq = ReopenIncidentRequest.builder()
                .rationale("New telemetry alerts observed from same attacker subnet")
                .build();

        SecurityIncidentDto reopened = incidentService.reopenIncident("SEC-INC-2026-0019", reopenReq, adminPrincipal);
        assertEquals("REOPENED", reopened.getStatus());
    }

    @Test
    @DisplayName("Scenario 16: Auditor Zero-Mutation Guard rejects modifications from auditor role")
    void test16_auditorZeroMutationGuard_rejectsAuditorMutations() {
        CreateIncidentRequest req = CreateIncidentRequest.builder()
                .title("Auditor Test Incident")
                .category("OTHER_SECURITY_INCIDENT")
                .detectionSource("TEST")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                incidentService.createIncident(req, auditorPrincipal));

        assertThrows(AccessDeniedException.class, () ->
                incidentService.transitionLifecycle("SEC-INC-2026-0001",
                        TransitionLifecycleRequest.builder().targetStatus("TRIAGED").reason("Test").build(), auditorPrincipal));

        assertThrows(AccessDeniedException.class, () ->
                incidentService.executeContainment("SEC-INC-2026-0001",
                        ExecuteContainmentRequest.builder().actionType("REVOKE_USER_SESSIONS").targetType("USER").targetIdentifier("test@test.com").reason("Test").build(), auditorPrincipal));
    }
}


package com.hyrrapp.modules.support.incident;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.incident.dto.*;
import com.hyrrapp.modules.support.incident.entity.*;
import com.hyrrapp.modules.support.incident.repository.*;
import com.hyrrapp.modules.support.incident.sanitizer.MajorIncidentSecretSanitizer;
import com.hyrrapp.modules.support.incident.service.impl.MajorIncidentCoordinationServiceImpl;
import com.hyrrapp.modules.support.incident.service.impl.MajorIncidentLifecycleServiceImpl;
import com.hyrrapp.modules.support.incident.service.impl.MajorIncidentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
public class MajorIncidentManagementTest {

    @Mock
    private MajorIncidentRepository incidentRepository;

    @Mock
    private MajorIncidentCaseLinkRepository caseLinkRepository;

    @Mock
    private MajorIncidentAssignmentHistoryRepository assignmentHistoryRepository;

    @Mock
    private MajorIncidentTimelineEventRepository timelineEventRepository;

    @Mock
    private MajorIncidentTaskRepository taskRepository;

    @Mock
    private MajorIncidentNoteRepository noteRepository;

    @Mock
    private MajorIncidentRelationshipRepository relationshipRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private MajorIncidentSecretSanitizer secretSanitizer;
    private SupportSecurityEvaluator securityEvaluator;

    private MajorIncidentServiceImpl incidentService;
    private MajorIncidentLifecycleServiceImpl lifecycleService;
    private MajorIncidentCoordinationServiceImpl coordinationService;

    private UserPrincipal commanderPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        secretSanitizer = new MajorIncidentSecretSanitizer();
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        incidentService = new MajorIncidentServiceImpl(
                incidentRepository,
                caseLinkRepository,
                taskRepository,
                timelineEventRepository,
                assignmentHistoryRepository,
                noteRepository,
                relationshipRepository,
                securityEvaluator,
                secretSanitizer
        );

        lifecycleService = new MajorIncidentLifecycleServiceImpl(
                incidentRepository,
                caseLinkRepository,
                taskRepository,
                timelineEventRepository,
                securityEvaluator,
                secretSanitizer
        );

        coordinationService = new MajorIncidentCoordinationServiceImpl(
                incidentRepository,
                caseLinkRepository,
                assignmentHistoryRepository,
                timelineEventRepository,
                taskRepository,
                noteRepository,
                relationshipRepository,
                securityEvaluator,
                secretSanitizer
        );

        commanderPrincipal = UserPrincipal.builder()
                .id(101L)
                .firstName("Incident")
                .lastName("Commander")
                .email("ic_commander@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(999L)
                .firstName("Auditor")
                .lastName("User")
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(commanderPrincipal, "token", commanderPrincipal.getAuthorities())
        );
    }

    @Test
    @DisplayName("AC-01: Successfully declare a Major Incident and generate INC reference and timeline event")
    void testDeclareMajorIncident_Success() {
        CreateMajorIncidentRequest request = new CreateMajorIncidentRequest();
        request.setTitle("Payment Gateway Outage");
        request.setDescription("All enterprise checkout transactions are failing with 504 Gateway Timeout.");
        request.setSeverity("SEV1");
        request.setPriority("P1_CRITICAL");
        request.setCategory("PLATFORM_OUTAGE");
        request.setSeverityJustification("Total failure of primary payment routing layer.");
        request.setIncidentCommanderId("101");
        request.setIncidentCommanderName("ic_commander");
        request.setAffectedService("stripe-gateway, order-svc");

        when(incidentRepository.count()).thenReturn(0L);
        when(incidentRepository.existsByIncidentReference(anyString())).thenReturn(false);
        when(incidentRepository.save(any(MajorIncidentEntity.class))).thenAnswer(invocation -> {
            MajorIncidentEntity entity = invocation.getArgument(0);
            entity.setId(10L);
            entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            return entity;
        });

        MajorIncidentResponse response = incidentService.createMajorIncident(request, commanderPrincipal);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertTrue(response.getIncidentReference().startsWith("INC-"));
        assertEquals("SEV1", response.getSeverity());
        assertEquals("P1_CRITICAL", response.getPriority());
        assertEquals("DECLARED", response.getStatus());

        verify(incidentRepository, times(1)).save(any(MajorIncidentEntity.class));
        verify(timelineEventRepository, atLeastOnce()).save(any(MajorIncidentTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-02: Missing severity justification throws IllegalArgumentException")
    void testDeclareMajorIncident_MissingSeverityJustification_ThrowsException() {
        CreateMajorIncidentRequest request = new CreateMajorIncidentRequest();
        request.setTitle("Degraded Latency");
        request.setDescription("Slow API responses");
        request.setSeverity("SEV2");
        request.setSeverityJustification("   "); // blank

        assertThrows(IllegalArgumentException.class, () -> incidentService.createMajorIncident(request, commanderPrincipal));
    }

    @Test
    @DisplayName("AC-03: Change incident severity with valid justification updates severity and timeline")
    void testChangeSeverity_Success() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(20L);
        incident.setIncidentReference("INC-2026-0020");
        incident.setTitle("Database Connection Spike");
        incident.setSeverity("SEV2");
        incident.setStatus("ACTIVE");
        incident.setVersion(1L);

        when(incidentRepository.findById(20L)).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(MajorIncidentEntity.class))).thenAnswer(i -> i.getArgument(0));

        ChangeIncidentSeverityRequest request = new ChangeIncidentSeverityRequest();
        request.setNewSeverity("SEV1");
        request.setJustification("Spike escalated to total database exhaustion.");
        request.setExpectedVersion(1L);

        MajorIncidentResponse response = lifecycleService.changeSeverity(20L, request, commanderPrincipal);

        assertEquals("SEV1", response.getSeverity());
        verify(incidentRepository, times(1)).save(incident);
        verify(timelineEventRepository, times(1)).save(any(MajorIncidentTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-04: Optimistic locking mismatch rejects mutation with IllegalStateException")
    void testChangeSeverity_OptimisticLockMismatch_ThrowsException() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(21L);
        incident.setVersion(2L); // Current version is 2

        when(incidentRepository.findById(21L)).thenReturn(Optional.of(incident));

        ChangeIncidentSeverityRequest request = new ChangeIncidentSeverityRequest();
        request.setNewSeverity("SEV3");
        request.setJustification("Downgrading to SEV3");
        request.setExpectedVersion(1L); // Stale version 1 provided

        assertThrows(IllegalStateException.class, () -> lifecycleService.changeSeverity(21L, request, commanderPrincipal));
    }

    @Test
    @DisplayName("AC-05: Legal lifecycle state transition from DECLARED to TRIAGED to ACTIVE")
    void testLegalStateTransitions() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(30L);
        incident.setIncidentReference("INC-2026-0030");
        incident.setStatus("DECLARED");
        incident.setVersion(0L);

        when(incidentRepository.findById(30L)).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(MajorIncidentEntity.class))).thenAnswer(i -> i.getArgument(0));

        TransitionIncidentStatusRequest triageReq = new TransitionIncidentStatusRequest();
        triageReq.setTargetStatus("TRIAGED");
        triageReq.setTransitionReason("Incident scope and impact verified.");
        triageReq.setExpectedVersion(0L);

        MajorIncidentResponse resp1 = lifecycleService.transitionStatus(30L, triageReq, commanderPrincipal);
        assertEquals("TRIAGED", resp1.getStatus());

        TransitionIncidentStatusRequest activeReq = new TransitionIncidentStatusRequest();
        activeReq.setTargetStatus("ACTIVE");
        activeReq.setTransitionReason("War room activated, remediation underway.");
        activeReq.setExpectedVersion(0L);

        MajorIncidentResponse resp2 = lifecycleService.transitionStatus(30L, activeReq, commanderPrincipal);
        assertEquals("ACTIVE", resp2.getStatus());
    }

    @Test
    @DisplayName("AC-06: Illegal lifecycle state transition from DECLARED to CLOSED throws IllegalStateException")
    void testIllegalStateTransition_ThrowsException() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(31L);
        incident.setStatus("DECLARED");
        incident.setVersion(0L);

        when(incidentRepository.findById(31L)).thenReturn(Optional.of(incident));

        TransitionIncidentStatusRequest req = new TransitionIncidentStatusRequest();
        req.setTargetStatus("CLOSED");
        req.setTransitionReason("Attempting to bypass resolution.");
        req.setExpectedVersion(0L);

        assertThrows(IllegalStateException.class, () -> lifecycleService.transitionStatus(31L, req, commanderPrincipal));
    }

    @Test
    @DisplayName("AC-07: Assign Incident Commander records assignment history and timeline event")
    void testAssignIncidentCommander_Success() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(40L);
        incident.setIncidentReference("INC-2026-0040");
        incident.setIncidentCommanderId("101");
        incident.setIncidentCommanderName("lead_alpha");
        incident.setVersion(0L);

        when(incidentRepository.findById(40L)).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(MajorIncidentEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(assignmentHistoryRepository.save(any(MajorIncidentAssignmentHistoryEntity.class))).thenAnswer(i -> {
            MajorIncidentAssignmentHistoryEntity entity = i.getArgument(0);
            entity.setId(401L);
            return entity;
        });

        AssignIncidentCommanderRequest request = new AssignIncidentCommanderRequest();
        request.setCommanderId("102");
        request.setCommanderName("lead_bravo");
        request.setAssignmentReason("Shift rotation handover with war room context.");
        request.setExpectedVersion(0L);

        MajorIncidentAssignmentHistoryResponse response = coordinationService.assignIncidentCommander(40L, request, commanderPrincipal);

        assertEquals("lead_bravo", response.getNewCommanderName());
        verify(assignmentHistoryRepository, times(1)).save(any(MajorIncidentAssignmentHistoryEntity.class));
        verify(timelineEventRepository, times(1)).save(any(MajorIncidentTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-08: Linking support case succeeds without mutating underlying ticket")
    void testLinkSupportCase_Success() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(50L);
        incident.setIncidentReference("INC-2026-0050");

        when(incidentRepository.findById(50L)).thenReturn(Optional.of(incident));
        when(caseLinkRepository.existsByIncidentIdAndCaseId(50L, "1001")).thenReturn(false);
        when(caseLinkRepository.save(any(MajorIncidentCaseLinkEntity.class))).thenAnswer(i -> {
            MajorIncidentCaseLinkEntity entity = i.getArgument(0);
            entity.setId(100L);
            entity.setAssociatedAt(LocalDateTime.now());
            return entity;
        });

        LinkSupportCaseRequest request = new LinkSupportCaseRequest();
        request.setCaseId("1001");
        request.setCaseReference("TCK-2026-9999");
        request.setCaseTitle("User reported payment checkout error");
        request.setCasePriority("HIGH");
        request.setCaseStatus("OPEN");
        request.setAssociationRationale("Direct symptom of gateway failure");

        MajorIncidentCaseLinkResponse response = coordinationService.linkSupportCase(50L, request, commanderPrincipal);

        assertNotNull(response);
        assertEquals("TCK-2026-9999", response.getCaseReference());
        assertEquals("User reported payment checkout error", response.getCaseTitle());
        verify(caseLinkRepository, times(1)).save(any(MajorIncidentCaseLinkEntity.class));
        verify(timelineEventRepository, times(1)).save(any(MajorIncidentTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-09: Duplicate link of same case reference to incident throws IllegalStateException")
    void testLinkSupportCase_Duplicate_ThrowsException() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(51L);

        when(incidentRepository.findById(51L)).thenReturn(Optional.of(incident));
        when(caseLinkRepository.existsByIncidentIdAndCaseId(51L, "1001")).thenReturn(true);

        LinkSupportCaseRequest request = new LinkSupportCaseRequest();
        request.setCaseId("1001");
        request.setCaseReference("TCK-2026-9999");
        request.setCaseTitle("User error");
        request.setAssociationRationale("Duplicate test");

        assertThrows(IllegalStateException.class, () -> coordinationService.linkSupportCase(51L, request, commanderPrincipal));
    }

    @Test
    @DisplayName("AC-10: Create and complete operational task updates task status and records completion notes")
    void testCreateAndCompleteIncidentTask_Success() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(60L);
        incident.setIncidentReference("INC-2026-0060");

        when(incidentRepository.findById(60L)).thenReturn(Optional.of(incident));
        when(taskRepository.save(any(MajorIncidentTaskEntity.class))).thenAnswer(i -> {
            MajorIncidentTaskEntity entity = i.getArgument(0);
            entity.setId(200L);
            entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            return entity;
        });

        CreateIncidentTaskRequest createReq = new CreateIncidentTaskRequest();
        createReq.setTitle("Restart payment worker pods");
        createReq.setPriority("P1_CRITICAL");
        createReq.setAssignedToName("devops_oncall");

        MajorIncidentTaskResponse taskResp = coordinationService.createTask(60L, createReq, commanderPrincipal);
        assertNotNull(taskResp);
        assertEquals("PENDING", taskResp.getStatus());

        MajorIncidentTaskEntity taskEntity = new MajorIncidentTaskEntity();
        taskEntity.setId(200L);
        taskEntity.setIncidentId(60L);
        taskEntity.setTaskReference(taskResp.getTaskReference());
        taskEntity.setTitle(taskResp.getTitle());
        taskEntity.setStatus("PENDING");

        when(taskRepository.findById(200L)).thenReturn(Optional.of(taskEntity));
        when(taskRepository.save(any(MajorIncidentTaskEntity.class))).thenAnswer(i -> i.getArgument(0));

        CompleteIncidentTaskRequest completeReq = new CompleteIncidentTaskRequest();
        completeReq.setCompletionNotes("Pods restarted cleanly, memory stabilized.");

        MajorIncidentTaskResponse completedResp = coordinationService.completeTask(60L, 200L, completeReq, commanderPrincipal);
        assertEquals("COMPLETED", completedResp.getStatus());
        assertEquals("Pods restarted cleanly, memory stabilized.", completedResp.getCompletionNotes());
    }

    @Test
    @DisplayName("AC-11: Adding internal operational note sanitizes secret tokens and credentials")
    void testAddInternalNote_SanitizesSecrets() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(70L);

        when(incidentRepository.findById(70L)).thenReturn(Optional.of(incident));
        when(noteRepository.save(any(MajorIncidentNoteEntity.class))).thenAnswer(i -> {
            MajorIncidentNoteEntity entity = i.getArgument(0);
            entity.setId(300L);
            entity.setCreatedAt(LocalDateTime.now());
            return entity;
        });

        AddIncidentNoteRequest request = new AddIncidentNoteRequest();
        request.setContent("Service responded with auth header Bearer eyJhbGciOiJIUzI1NiJ9.secretKeyTokenValue.xyz");

        MajorIncidentNoteResponse noteResp = coordinationService.addInternalNote(70L, request, commanderPrincipal);
        assertNotNull(noteResp);
        assertTrue(noteResp.getContent().contains("[REDACTED_TOKEN]"));
        assertFalse(noteResp.getContent().contains("secretKeyTokenValue"));
    }

    @Test
    @DisplayName("AC-12: Resolve and Close workflows transition status to RESOLVED and CLOSED with required summaries")
    void testResolveAndCloseMajorIncident_Success() {
        MajorIncidentEntity incident = new MajorIncidentEntity();
        incident.setId(80L);
        incident.setIncidentReference("INC-2026-0080");
        incident.setStatus("ACTIVE");
        incident.setVersion(0L);

        when(incidentRepository.findById(80L)).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(MajorIncidentEntity.class))).thenAnswer(i -> i.getArgument(0));

        ResolveMajorIncidentRequest resolveReq = new ResolveMajorIncidentRequest();
        resolveReq.setResolutionSummary("Traffic rerouted to secondary gateway cluster.");
        resolveReq.setResolutionType("WORKAROUND");
        resolveReq.setExpectedVersion(0L);

        MajorIncidentResponse resolvedResp = lifecycleService.resolveIncident(80L, resolveReq, commanderPrincipal);
        assertEquals("RESOLVED", resolvedResp.getStatus());

        CloseMajorIncidentRequest closeReq = new CloseMajorIncidentRequest();
        closeReq.setClosureNotes("Post-incident review complete and documented.");
        closeReq.setExpectedVersion(0L);

        MajorIncidentResponse closedResp = lifecycleService.closeIncident(80L, closeReq, commanderPrincipal);
        assertEquals("CLOSED", closedResp.getStatus());
    }

    @Test
    @DisplayName("AC-13: Support Auditor is strictly read-only and blocked from declaring incidents (Auditor Zero-Mutation Guard)")
    void testAuditorZeroMutationGuard() {
        // Authenticate as auditor
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(auditorPrincipal, "token", auditorPrincipal.getAuthorities())
        );

        // Evaluate auditor on SupportSecurityEvaluator
        assertFalse(securityEvaluator.canDeclareMajorIncident());
        assertFalse(securityEvaluator.canUpdateMajorIncident(10L));
        assertFalse(securityEvaluator.canChangeMajorIncidentSeverity(10L));
        assertFalse(securityEvaluator.canTransitionMajorIncidentStatus(10L));
        assertFalse(securityEvaluator.canAssignIncidentCommander(10L));
        assertFalse(securityEvaluator.canLinkSupportCase(10L));
        assertFalse(securityEvaluator.canUnlinkSupportCase(10L));
        assertFalse(securityEvaluator.canManageIncidentTasks(10L));
        assertFalse(securityEvaluator.canAddIncidentNote(10L));
        assertFalse(securityEvaluator.canResolveMajorIncident(10L));
        assertFalse(securityEvaluator.canCloseMajorIncident(10L));
        assertFalse(securityEvaluator.canCancelMajorIncident(10L));

        // Read is allowed for auditor
        assertTrue(securityEvaluator.canViewMajorIncidents());

        // Authenticate as commander
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(commanderPrincipal, "token", commanderPrincipal.getAuthorities())
        );

        // Commander is allowed for mutation
        assertTrue(securityEvaluator.canDeclareMajorIncident());
        assertTrue(securityEvaluator.canResolveMajorIncident(10L));
    }
}

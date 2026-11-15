package com.hyrrapp.modules.support.monitoring;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.automation.entity.AutomationExecutionEntity;
import com.hyrrapp.modules.support.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.support.integration.dto.ReplayDeliveryRequest;
import com.hyrrapp.modules.support.integration.dto.WebhookDeliveryDto;
import com.hyrrapp.modules.support.integration.entity.WebhookDeliveryEntity;
import com.hyrrapp.modules.support.integration.repository.WebhookDeliveryRepository;
import com.hyrrapp.modules.support.integration.service.WebhookDeliveryService;
import com.hyrrapp.modules.support.job.dto.BackgroundJobDto;
import com.hyrrapp.modules.support.job.dto.RequeueJobRequest;
import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;
import com.hyrrapp.modules.support.job.repository.BackgroundJobRepository;
import com.hyrrapp.modules.support.job.service.BackgroundJobRecoveryService;
import com.hyrrapp.modules.support.monitoring.adapter.*;
import com.hyrrapp.modules.support.monitoring.dto.*;
import com.hyrrapp.modules.support.monitoring.entity.*;
import com.hyrrapp.modules.support.monitoring.repository.*;
import com.hyrrapp.modules.support.monitoring.service.impl.*;
import com.hyrrapp.modules.support.notification.entity.NotificationDeliveryEntity;
import com.hyrrapp.modules.support.notification.repository.NotificationDeliveryRepository;
import com.hyrrapp.modules.support.notification.repository.NotificationRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AutomationMonitoringServiceTest {

    @Mock
    private AutomationExecutionRepository automationExecutionRepository;

    @Mock
    private BackgroundJobRepository backgroundJobRepository;

    @Mock
    private BackgroundJobRecoveryService backgroundJobRecoveryService;

    @Mock
    private NotificationDeliveryRepository notificationDeliveryRepository;

    @Mock
    private NotificationRecordRepository notificationRecordRepository;

    @Mock
    private WebhookDeliveryRepository webhookDeliveryRepository;

    @Mock
    private WebhookDeliveryService webhookDeliveryService;

    @Mock
    private AutomationInvestigationRepository investigationRepository;

    @Mock
    private InvestigationNoteRepository noteRepository;

    @Mock
    private InvestigationAuditEventRepository auditRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private WorkflowAutomationSourceAdapter workflowAdapter;
    private BackgroundJobSourceAdapter backgroundJobAdapter;
    private NotificationDeliverySourceAdapter notificationAdapter;
    private WebhookDeliverySourceAdapter webhookAdapter;

    private AutomationMonitoringServiceImpl monitoringService;
    private FailureInvestigationServiceImpl investigationService;
    private DelegatedRecoveryServiceImpl recoveryService;
    private SupportSecurityEvaluator securityEvaluator;

    @BeforeEach
    void setUp() {
        workflowAdapter = new WorkflowAutomationSourceAdapter(automationExecutionRepository);
        backgroundJobAdapter = new BackgroundJobSourceAdapter(backgroundJobRepository, backgroundJobRecoveryService);
        notificationAdapter = new NotificationDeliverySourceAdapter(notificationDeliveryRepository, notificationRecordRepository);
        webhookAdapter = new WebhookDeliverySourceAdapter(webhookDeliveryRepository, webhookDeliveryService);

        List<AutomationSourceAdapter> adapters = List.of(workflowAdapter, backgroundJobAdapter, notificationAdapter, webhookAdapter);

        monitoringService = new AutomationMonitoringServiceImpl(adapters, investigationRepository);
        investigationService = new FailureInvestigationServiceImpl(investigationRepository, noteRepository, auditRepository);
        recoveryService = new DelegatedRecoveryServiceImpl(adapters, auditRepository, investigationService);
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);
    }

    @Test
    @DisplayName("Test 1: Unified executions aggregation across all Phase 19 source adapters")
    void testUnifiedExecutions_AggregatesFromAllAdapters() {
        AutomationExecutionEntity wf = AutomationExecutionEntity.builder()
                .executionId("AUT-EX-1")
                .overallOutcome("COMPLETED")
                .startTime(LocalDateTime.now().minusMinutes(5))
                .correlationId("CORR-ALL-1")
                .build();

        BackgroundJobEntity job = BackgroundJobEntity.builder()
                .jobId("SBJ-JOB-1")
                .jobType("WEBHOOK_OUTBOUND_DELIVERY")
                .status("SUCCEEDED")
                .createdAt(Instant.now().minusSeconds(180))
                .startedAt(Instant.now().minusSeconds(180))
                .completedAt(Instant.now().minusSeconds(175))
                .correlationId("CORR-ALL-1")
                .build();

        NotificationDeliveryEntity notif = NotificationDeliveryEntity.builder()
                .deliveryId("NOTIF-DEL-1")
                .notificationRecordId("REC-1")
                .channel("EMAIL")
                .status("DELIVERED")
                .destination("customer@example.com")
                .createdAt(Instant.now().minusSeconds(120))
                .build();

        WebhookDeliveryEntity webhook = WebhookDeliveryEntity.builder()
                .deliveryId("DLV-WH-1")
                .subscriptionId("SUB-1")
                .integrationId("INT-1")
                .eventId("EVT-1")
                .eventType("TICKET_CREATED")
                .destinationUrl("https://partner.com/webhook")
                .status("SUCCEEDED")
                .createdAt(Instant.now().minusSeconds(60))
                .deliveredAt(Instant.now().minusSeconds(58))
                .build();

        when(automationExecutionRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(List.of(wf)));
        when(backgroundJobRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(List.of(job)));
        when(notificationDeliveryRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(List.of(notif)));
        when(webhookDeliveryRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(List.of(webhook)));

        MonitoringQueryFilter filter = MonitoringQueryFilter.builder().size(50).build();
        List<UnifiedExecutionDto> unified = monitoringService.getUnifiedExecutions(filter);

        assertEquals(4, unified.size());
        assertTrue(unified.stream().anyMatch(e -> e.getSourceModule().equals("WORKFLOW_AUTOMATION")));
        assertTrue(unified.stream().anyMatch(e -> e.getSourceModule().equals("BACKGROUND_JOB")));
        assertTrue(unified.stream().anyMatch(e -> e.getSourceModule().equals("NOTIFICATION_DELIVERY")));
        assertTrue(unified.stream().anyMatch(e -> e.getSourceModule().equals("WEBHOOK_DELIVERY")));
    }

    @Test
    @DisplayName("Test 2: Dashboard metrics calculates accurate aggregated KPIs and failure rates")
    void testDashboardMetrics_CalculatesAccurateKPIs() {
        BackgroundJobEntity succeededJob = BackgroundJobEntity.builder()
                .jobId("SBJ-1")
                .status("SUCCEEDED")
                .startedAt(Instant.now().minusSeconds(10))
                .completedAt(Instant.now())
                .build();

        BackgroundJobEntity failedJob = BackgroundJobEntity.builder()
                .jobId("SBJ-2")
                .status("DEAD_LETTERED")
                .lastErrorCategory("TIMEOUT")
                .startedAt(Instant.now().minusSeconds(10))
                .completedAt(Instant.now())
                .build();

        when(automationExecutionRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(backgroundJobRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(List.of(succeededJob, failedJob)));
        when(notificationDeliveryRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(webhookDeliveryRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(Collections.emptyList()));

        when(investigationRepository.countByStatus("OPEN")).thenReturn(1L);
        when(investigationRepository.countByStatus("INVESTIGATING")).thenReturn(0L);
        when(investigationRepository.countByStatus("MITIGATION_IN_PROGRESS")).thenReturn(0L);

        MonitoringDashboardMetricsDto metrics = monitoringService.getDashboardMetrics(MonitoringQueryFilter.builder().build());

        assertEquals(2, metrics.getTotalExecutions());
        assertEquals(1, metrics.getSuccessfulExecutions());
        assertEquals(1, metrics.getDeadLetteredExecutions());
        assertEquals(50.0, metrics.getFailureRatePercent());
        assertEquals(1, metrics.getActiveInvestigationsCount());
        assertTrue(metrics.getSourceAvailability().get("BACKGROUND_JOB"));
    }

    @Test
    @DisplayName("Test 3: Execution timeline reconstructs events chronologically")
    void testExecutionTimeline_ReconstructsChronologicalEvents() {
        BackgroundJobEntity job = BackgroundJobEntity.builder()
                .jobId("SBJ-TIMELINE-1")
                .jobType("WEBHOOK_OUTBOUND_DELIVERY")
                .status("SUCCEEDED")
                .createdAt(Instant.now().minusSeconds(100))
                .startedAt(Instant.now().minusSeconds(90))
                .completedAt(Instant.now().minusSeconds(85))
                .correlationId("CORR-TIMELINE-100")
                .build();

        when(backgroundJobRepository.findByCorrelationIdOrderByCreatedAtDesc(eq("CORR-TIMELINE-100"), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        List<ExecutionTimelineEventDto> timeline = monitoringService.getExecutionTimeline("CORR-TIMELINE-100", null, null);

        assertNotNull(timeline);
        assertTrue(timeline.size() >= 2);
        // Verify chronological ascending order
        for (int i = 0; i < timeline.size() - 1; i++) {
            assertTrue(timeline.get(i).getTimestamp().compareTo(timeline.get(i + 1).getTimestamp()) <= 0);
        }
    }

    @Test
    @DisplayName("Test 4: Create investigation records entity in OPEN status and writes audit log")
    void testCreateInvestigation_Success() {
        CreateInvestigationRequest request = CreateInvestigationRequest.builder()
                .sourceModule("BACKGROUND_JOB")
                .sourceRecordId("SBJ-FAIL-01")
                .correlationId("CORR-INV-1")
                .severity("HIGH")
                .failureCategory("REMOTE_SERVICE_FAILURE")
                .observedSymptoms("Worker timed out after 3 retries")
                .tenantId(10L)
                .build();

        when(investigationRepository.save(any(AutomationInvestigationEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InvestigationDto result = investigationService.createInvestigation(request, "lead_investigator");

        assertNotNull(result);
        assertNotNull(result.getInvestigationId());
        assertEquals("OPEN", result.getStatus());
        assertEquals("HIGH", result.getSeverity());
        assertEquals("BACKGROUND_JOB", result.getSourceModule());
        verify(investigationRepository, times(1)).save(any(AutomationInvestigationEntity.class));
        verify(auditRepository, times(1)).save(any(InvestigationAuditEventEntity.class));
    }

    @Test
    @DisplayName("Test 5: Update investigation metadata and state")
    void testUpdateInvestigation_Success() {
        AutomationInvestigationEntity entity = AutomationInvestigationEntity.builder()
                .investigationId("INV-UPD-01")
                .status("OPEN")
                .severity("MEDIUM")
                .build();

        when(investigationRepository.findById("INV-UPD-01")).thenReturn(Optional.of(entity));
        when(investigationRepository.save(any(AutomationInvestigationEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UpdateInvestigationRequest request = UpdateInvestigationRequest.builder()
                .status("INVESTIGATING")
                .severity("CRITICAL")
                .assignedInvestigator("agent_alice")
                .suspectedCause("Database connection pool exhaustion")
                .build();

        InvestigationDto updated = investigationService.updateInvestigation("INV-UPD-01", request, "lead");

        assertEquals("INVESTIGATING", updated.getStatus());
        assertEquals("CRITICAL", updated.getSeverity());
        assertEquals("agent_alice", updated.getAssignedInvestigator());
    }

    @Test
    @DisplayName("Test 6: Closed investigation cannot be updated without reopening")
    void testUpdateInvestigation_Closed_Throws() {
        AutomationInvestigationEntity entity = AutomationInvestigationEntity.builder()
                .investigationId("INV-CLOSED-01")
                .status("CLOSED")
                .build();

        when(investigationRepository.findById("INV-CLOSED-01")).thenReturn(Optional.of(entity));

        UpdateInvestigationRequest request = UpdateInvestigationRequest.builder()
                .severity("LOW")
                .build();

        assertThrows(IllegalStateException.class, () ->
                investigationService.updateInvestigation("INV-CLOSED-01", request, "lead"));
    }

    @Test
    @DisplayName("Test 7: Add investigation note appends finding and updates timestamp")
    void testAddNote_Success() {
        AutomationInvestigationEntity entity = AutomationInvestigationEntity.builder()
                .investigationId("INV-NOTE-01")
                .status("OPEN")
                .build();

        when(investigationRepository.findById("INV-NOTE-01")).thenReturn(Optional.of(entity));
        when(noteRepository.save(any(InvestigationNoteEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AddInvestigationNoteRequest request = AddInvestigationNoteRequest.builder()
                .noteType("DIAGNOSTIC_FINDING")
                .content("Discovered downstream proxy returns 502 Bad Gateway")
                .build();

        InvestigationNoteDto note = investigationService.addNote("INV-NOTE-01", request, "agent_bob");

        assertNotNull(note);
        assertEquals("DIAGNOSTIC_FINDING", note.getNoteType());
        assertEquals("agent_bob", note.getAuthor());
        verify(noteRepository, times(1)).save(any(InvestigationNoteEntity.class));
    }

    @Test
    @DisplayName("Test 8: Resolve investigation sets RESOLVED status, summary, and resolution timestamp")
    void testResolveInvestigation_Success() {
        AutomationInvestigationEntity entity = AutomationInvestigationEntity.builder()
                .investigationId("INV-RES-01")
                .status("INVESTIGATING")
                .build();

        when(investigationRepository.findById("INV-RES-01")).thenReturn(Optional.of(entity));
        when(investigationRepository.save(any(AutomationInvestigationEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ResolveInvestigationRequest request = ResolveInvestigationRequest.builder()
                .resolutionSummary("Proxy configuration updated to allow keepalive headers")
                .confirmedRootCause("HAProxy buffer overrun on large payloads")
                .build();

        InvestigationDto resolved = investigationService.resolveInvestigation("INV-RES-01", request, "manager");

        assertEquals("RESOLVED", resolved.getStatus());
        assertEquals("Proxy configuration updated to allow keepalive headers", resolved.getResolutionSummary());
        assertNotNull(resolved.getResolvedAt());
        assertEquals("manager", resolved.getResolvedBy());
    }

    @Test
    @DisplayName("Test 9: Reopen investigation resets status and appends audit record")
    void testReopenInvestigation_Success() {
        AutomationInvestigationEntity entity = AutomationInvestigationEntity.builder()
                .investigationId("INV-REOPEN-01")
                .status("RESOLVED")
                .resolvedAt(Instant.now().minusSeconds(3600))
                .build();

        when(investigationRepository.findById("INV-REOPEN-01")).thenReturn(Optional.of(entity));
        when(investigationRepository.save(any(AutomationInvestigationEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(noteRepository.save(any(InvestigationNoteEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InvestigationDto reopened = investigationService.reopenInvestigation("INV-REOPEN-01", "Failure recurred in US-East", "lead");

        assertEquals("REOPENED", reopened.getStatus());
        assertNull(reopened.getResolvedAt());
    }

    @Test
    @DisplayName("Test 10: Delegated recovery for background job invokes Module 93 requeueDeadLetterJob")
    void testDelegatedRecovery_BackgroundJob_InvokesModule93() {
        RecoveryRequestDto request = RecoveryRequestDto.builder()
                .sourceModule("BACKGROUND_JOB")
                .sourceRecordId("SBJ-DEAD-100")
                .recoveryAction("REQUEUE_JOB")
                .reason("Network connectivity restored")
                .build();

        BackgroundJobDto requeuedJob = BackgroundJobDto.builder()
                .jobId("SBJ-DEAD-100")
                .status("QUEUED")
                .correlationId("CORR-REC-1")
                .build();

        when(backgroundJobRecoveryService.requeueDeadLetterJob(eq("SBJ-DEAD-100"), any(RequeueJobRequest.class), eq("admin")))
                .thenReturn(requeuedJob);

        RecoveryResultDto result = recoveryService.executeRecovery(request, "admin");

        assertTrue(result.isSuccess());
        assertEquals("QUEUED", result.getOutcomeStatus());
        assertEquals("SBJ-DEAD-100", result.getSourceRecordId());
        verify(backgroundJobRecoveryService, times(1))
                .requeueDeadLetterJob(eq("SBJ-DEAD-100"), any(RequeueJobRequest.class), eq("admin"));
        verify(auditRepository, times(1)).save(any(InvestigationAuditEventEntity.class));
    }

    @Test
    @DisplayName("Test 11: Delegated recovery for webhook delivery invokes Module 94 replayDelivery")
    void testDelegatedRecovery_WebhookDelivery_InvokesModule94() {
        RecoveryRequestDto request = RecoveryRequestDto.builder()
                .sourceModule("WEBHOOK_DELIVERY")
                .sourceRecordId("DLV-FAILED-50")
                .recoveryAction("REPLAY_DELIVERY")
                .reason("Partner endpoint back online")
                .build();

        WebhookDeliveryDto replayedDelivery = WebhookDeliveryDto.builder()
                .deliveryId("DLV-FAILED-50")
                .status("SUCCEEDED")
                .httpStatusCode(200)
                .eventId("EVT-WH-50")
                .build();

        when(webhookDeliveryService.replayDelivery(eq("DLV-FAILED-50"), any(ReplayDeliveryRequest.class), eq("admin")))
                .thenReturn(replayedDelivery);

        RecoveryResultDto result = recoveryService.executeRecovery(request, "admin");

        assertTrue(result.isSuccess());
        assertEquals("SUCCEEDED", result.getOutcomeStatus());
        assertEquals("DLV-FAILED-50", result.getSourceRecordId());
        verify(webhookDeliveryService, times(1))
                .replayDelivery(eq("DLV-FAILED-50"), any(ReplayDeliveryRequest.class), eq("admin"));
    }

    @Test
    @DisplayName("Test 12: Auditor Zero-Mutation Guard enforces strict read-only for auditors")
    void testAuditorZeroMutationGuard_BlocksMutations() {
        UserPrincipal auditor = UserPrincipal.builder()
                .id(99L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        UserPrincipal admin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_ADMIN")))
                .build();

        // Auditor read permissions
        assertTrue(securityEvaluator.canViewMonitoring(auditor));

        // Auditor mutation permissions (strictly blocked)
        assertFalse(securityEvaluator.canManageInvestigations(auditor));
        assertFalse(securityEvaluator.canPerformRecovery(auditor));

        // Admin has full permissions
        assertTrue(securityEvaluator.canViewMonitoring(admin));
        assertTrue(securityEvaluator.canManageInvestigations(admin));
        assertTrue(securityEvaluator.canPerformRecovery(admin));
    }
}

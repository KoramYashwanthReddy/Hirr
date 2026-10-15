package com.hyrrapp.modules.company;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.CaseSlaDetailResponse;
import com.hyrrapp.modules.company.dto.ManualEscalationRequest;
import com.hyrrapp.modules.company.dto.SlaDashboardSummaryResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.CompanyWorkflowEngineService;
import com.hyrrapp.modules.company.service.VerificationSlaCalculator;
import com.hyrrapp.modules.company.service.VerificationSlaPolicyService;
import com.hyrrapp.modules.company.service.impl.VerificationSlaServiceImpl;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Module 20: Verification SLA Service Unit & Business Logic Tests")
public class VerificationSlaServiceTest {

    private VerificationCaseSlaTrackerRepository trackerRepository;
    private VerificationSlaPolicyRepository policyRepository;
    private VerificationEscalationHistoryRepository historyRepository;
    private CompanyVerificationCaseRepository caseRepository;
    private VerificationAuditEventRepository auditEventRepository;
    private UserRepository userRepository;
    private VerificationSlaPolicyService policyService;
    private VerificationSlaCalculator slaCalculator;
    private NotificationService notificationService;
    private CompanyWorkflowEngineService workflowEngine;
    private com.hyrrapp.modules.company.service.CompanyVerificationNotificationService verificationNotificationService;

    private VerificationSlaServiceImpl slaService;

    private VerificationSlaPolicy standardPolicy;
    private Company company;
    private CompanyVerificationCase verifCase;
    private User reviewer;
    private User newReviewer;
    private User admin;

    @BeforeEach
    void setUp() {
        trackerRepository = mock(VerificationCaseSlaTrackerRepository.class);
        policyRepository = mock(VerificationSlaPolicyRepository.class);
        historyRepository = mock(VerificationEscalationHistoryRepository.class);
        caseRepository = mock(CompanyVerificationCaseRepository.class);
        auditEventRepository = mock(VerificationAuditEventRepository.class);
        userRepository = mock(UserRepository.class);
        policyService = mock(VerificationSlaPolicyService.class);
        slaCalculator = new VerificationSlaCalculator();
        notificationService = mock(NotificationService.class);
        workflowEngine = mock(CompanyWorkflowEngineService.class);
        verificationNotificationService = mock(com.hyrrapp.modules.company.service.CompanyVerificationNotificationService.class);

        slaService = new VerificationSlaServiceImpl(
                trackerRepository,
                policyRepository,
                historyRepository,
                caseRepository,
                auditEventRepository,
                userRepository,
                policyService,
                slaCalculator,
                notificationService,
                workflowEngine,
                verificationNotificationService
        );

        standardPolicy = VerificationSlaPolicy.builder()
                .id(1L)
                .policyKey("STANDARD_DEFAULT")
                .name("Standard Default 48h")
                .targetDurationHours(48)
                .durationType(VerificationSlaDurationType.CALENDAR_HOURS)
                .reminderThresholdHours(12)
                .escalationThresholdHours(0)
                .businessHoursStart(9)
                .businessHoursEnd(18)
                .active(true)
                .build();

        when(policyService.resolvePolicyForCase(any())).thenReturn(standardPolicy);

        company = Company.builder()
                .id(101L)
                .name("Acme Global")
                .build();

        reviewer = User.builder()
                .id(5L)
                .email("reviewer@hyrrapp.com")
                .name("Alice Reviewer")
                .role(Role.ADMIN)
                .build();

        newReviewer = User.builder()
                .id(6L)
                .email("lead@hyrrapp.com")
                .name("Senior Lead Reviewer")
                .role(Role.ADMIN)
                .build();

        admin = User.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .name("Super Admin")
                .role(Role.SUPER_ADMIN)
                .build();

        verifCase = CompanyVerificationCase.builder()
                .id(1001L)
                .caseNumber("HIRR-VER-101")
                .company(company)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .assignedReviewer(reviewer)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build();

        when(caseRepository.findById(1001L)).thenReturn(Optional.of(verifCase));
        when(caseRepository.findByCaseNumber("HIRR-VER-101")).thenReturn(Optional.of(verifCase));
        when(userRepository.findById(6L)).thenReturn(Optional.of(newReviewer));
        when(trackerRepository.save(any(VerificationCaseSlaTracker.class))).thenAnswer(inv -> inv.getArgument(0));
        when(workflowEngine.assignReviewer(eq(1001L), any(), any())).thenReturn(verifCase);
    }

    @Test
    @DisplayName("Should successfully initialize SLA tracker for a new verification case")
    void testInitializeTrackerForCase() {
        when(trackerRepository.findByVerificationCaseId(1001L)).thenReturn(Optional.empty());

        VerificationCaseSlaTracker tracker = slaService.initializeOrUpdateCaseSla(verifCase);

        assertNotNull(tracker);
        assertEquals(verifCase, tracker.getVerificationCase());
        assertEquals(standardPolicy, tracker.getPolicy());
        assertEquals(VerificationSlaStatus.ON_TRACK, tracker.getStatus());
        assertNotNull(tracker.getSlaDeadline());
        assertFalse(tracker.isReminderSent());
        assertEquals(VerificationEscalationLevel.NONE, tracker.getEscalationLevel());

        verify(trackerRepository).save(any(VerificationCaseSlaTracker.class));
    }

    @Test
    @DisplayName("Should return existing tracker if already initialized")
    void testInitializeTrackerReturnsExisting() {
        VerificationCaseSlaTracker existing = VerificationCaseSlaTracker.builder()
                .id(50L)
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .status(VerificationSlaStatus.ON_TRACK)
                .slaStartTime(LocalDateTime.now().minusHours(10))
                .slaDeadline(LocalDateTime.now().plusHours(40))
                .build();

        when(trackerRepository.findByVerificationCaseId(1001L)).thenReturn(Optional.of(existing));

        VerificationCaseSlaTracker result = slaService.initializeOrUpdateCaseSla(verifCase);
        assertNotNull(result);
        assertEquals(50L, result.getId());
        verify(trackerRepository).save(any(VerificationCaseSlaTracker.class));
    }

    @Test
    @DisplayName("Should detect approaching deadline and send reminder without duplicating")
    void testApproachingDeadlineReminderAndNoDuplicate() {
        VerificationCaseSlaTracker tracker = VerificationCaseSlaTracker.builder()
                .id(10L)
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .status(VerificationSlaStatus.ON_TRACK)
                .slaStartTime(LocalDateTime.now().minusHours(40))
                .slaDeadline(LocalDateTime.now().plusHours(8)) // 8h remaining (< 12h threshold)
                .reminderSent(false)
                .escalationLevel(VerificationEscalationLevel.NONE)
                .build();

        when(trackerRepository.findActiveTrackersForEvaluation(anyList())).thenReturn(List.of(tracker));
        when(trackerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1st Execution: reminder sent
        int scanned = slaService.evaluateSlaForActiveCases();
        assertTrue(scanned >= 1);
        assertTrue(tracker.isReminderSent());
        assertEquals(VerificationSlaStatus.APPROACHING_DEADLINE, tracker.getStatus());
        verify(notificationService, times(1)).createNotification(any(CreateNotificationCommand.class));

        // 2nd Execution: duplicate reminder prevented because reminderSent == true
        reset(notificationService);
        slaService.evaluateSlaForActiveCases();
        verify(notificationService, never()).createNotification(any(CreateNotificationCommand.class));
    }

    @Test
    @DisplayName("Should automatically escalate overdue application to LEVEL_1")
    void testAutomaticOverdueEscalation() {
        VerificationCaseSlaTracker tracker = VerificationCaseSlaTracker.builder()
                .id(11L)
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .status(VerificationSlaStatus.APPROACHING_DEADLINE)
                .slaStartTime(LocalDateTime.now().minusHours(50))
                .slaDeadline(LocalDateTime.now().minusHours(2)) // 2h overdue
                .reminderSent(true)
                .escalationLevel(VerificationEscalationLevel.NONE)
                .build();

        when(trackerRepository.findActiveTrackersForEvaluation(anyList())).thenReturn(List.of(tracker));
        when(trackerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        int scanned = slaService.evaluateSlaForActiveCases();
        assertTrue(scanned >= 1);
        assertEquals(VerificationSlaStatus.OVERDUE, tracker.getStatus());
        assertEquals(VerificationEscalationLevel.LEVEL_1, tracker.getEscalationLevel());

        // Verify escalation history recorded
        ArgumentCaptor<VerificationEscalationHistory> historyCaptor = ArgumentCaptor.forClass(VerificationEscalationHistory.class);
        verify(historyRepository).save(historyCaptor.capture());
        VerificationEscalationHistory recorded = historyCaptor.getValue();
        assertEquals(VerificationEscalationTriggerType.AUTOMATIC, recorded.getTriggerType());
        assertEquals(VerificationEscalationLevel.LEVEL_1, recorded.getEscalationLevel());
        assertTrue(recorded.getReason().contains("exceeded SLA deadline"));

        // Verify breach notification sent to assigned reviewer
        verify(notificationService).createNotification(any(CreateNotificationCommand.class));
    }

    @Test
    @DisplayName("Should successfully execute authorized manual escalation with reviewer reassignment")
    void testManualEscalationWithReassignment() {
        VerificationCaseSlaTracker tracker = VerificationCaseSlaTracker.builder()
                .id(12L)
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .status(VerificationSlaStatus.ON_TRACK)
                .slaStartTime(LocalDateTime.now().minusHours(5))
                .slaDeadline(LocalDateTime.now().plusHours(43))
                .escalationLevel(VerificationEscalationLevel.NONE)
                .build();

        when(trackerRepository.findByVerificationCaseId(1001L)).thenReturn(Optional.of(tracker));
        when(trackerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(caseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ManualEscalationRequest request = ManualEscalationRequest.builder()
                .reason("Urgent enterprise executive request for accelerated verification")
                .targetReviewerUserId(6L)
                .build();

        CaseSlaDetailResponse response = slaService.manualEscalateCase(1001L, request, admin);

        assertNotNull(response);
        assertEquals(VerificationSlaStatus.ESCALATED, tracker.getStatus());
        assertEquals(VerificationEscalationLevel.LEVEL_2, tracker.getEscalationLevel());

        // Reassignment via workflow engine verified
        verify(workflowEngine).assignReviewer(1001L, admin, newReviewer);

        // Escalation history logged
        verify(historyRepository).save(any(VerificationEscalationHistory.class));
    }

    @Test
    @DisplayName("Should reject manual escalation if reason is blank")
    void testManualEscalationRejectsBlankReason() {
        ManualEscalationRequest request = ManualEscalationRequest.builder()
                .reason("   ")
                .build();

        assertThrows(RuntimeException.class, () -> {
            slaService.manualEscalateCase(1001L, request, admin);
        });
    }

    @Test
    @DisplayName("Should pause SLA when corrections are requested and resume extending the deadline")
    void testPauseAndResumeSla() {
        LocalDateTime initialDeadline = LocalDateTime.of(2026, 10, 20, 12, 0);

        VerificationCaseSlaTracker tracker = VerificationCaseSlaTracker.builder()
                .id(15L)
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .status(VerificationSlaStatus.ON_TRACK)
                .slaStartTime(LocalDateTime.now().minusHours(5))
                .slaDeadline(initialDeadline)
                .totalPausedDurationMinutes(0L)
                .build();

        when(trackerRepository.findByVerificationCaseId(1001L)).thenReturn(Optional.of(tracker));
        when(trackerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1. Pause SLA
        slaService.pauseSla(1001L, "Documents missing seal", admin);
        assertEquals(VerificationSlaStatus.PAUSED, tracker.getStatus());
        assertTrue(tracker.isPaused());
        assertNotNull(tracker.getPausedAt());

        // Simulate 120 minutes passed while paused
        tracker.setPausedAt(LocalDateTime.now().minusMinutes(120));

        // 2. Resume SLA
        slaService.resumeSla(1001L, admin);
        assertFalse(tracker.isPaused());
        assertNull(tracker.getPausedAt());
        assertTrue(tracker.getTotalPausedDurationMinutes() >= 120L);
        // Deadline should be pushed out by 120 minutes
        assertEquals(initialDeadline.plusMinutes(120), tracker.getSlaDeadline());
    }

    @Test
    @DisplayName("Should mark SLA as completed when verification case finishes")
    void testCompleteSlaForCase() {
        VerificationCaseSlaTracker tracker = VerificationCaseSlaTracker.builder()
                .id(16L)
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .status(VerificationSlaStatus.ON_TRACK)
                .slaStartTime(LocalDateTime.now().minusHours(10))
                .slaDeadline(LocalDateTime.now().plusHours(38))
                .build();

        when(trackerRepository.findByVerificationCaseId(1001L)).thenReturn(Optional.of(tracker));
        when(trackerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        slaService.completeSla(1001L);

        assertEquals(VerificationSlaStatus.COMPLETED, tracker.getStatus());
        assertNotNull(tracker.getActualCompletedAt());
        verify(trackerRepository).save(tracker);
    }

    @Test
    @DisplayName("Should aggregate dashboard summary accurately")
    void testDashboardSummary() {
        VerificationCaseSlaTracker t1 = VerificationCaseSlaTracker.builder()
                .status(VerificationSlaStatus.ON_TRACK)
                .slaStartTime(LocalDateTime.now().minusHours(2))
                .slaDeadline(LocalDateTime.now().plusHours(20))
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .build();

        VerificationCaseSlaTracker t2 = VerificationCaseSlaTracker.builder()
                .status(VerificationSlaStatus.APPROACHING_DEADLINE)
                .slaStartTime(LocalDateTime.now().minusHours(40))
                .slaDeadline(LocalDateTime.now().plusHours(2))
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .build();

        VerificationCaseSlaTracker t3 = VerificationCaseSlaTracker.builder()
                .status(VerificationSlaStatus.OVERDUE)
                .slaStartTime(LocalDateTime.now().minusHours(55))
                .slaDeadline(LocalDateTime.now().minusHours(5))
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .build();

        VerificationCaseSlaTracker t4 = VerificationCaseSlaTracker.builder()
                .status(VerificationSlaStatus.ESCALATED)
                .escalated(true)
                .slaStartTime(LocalDateTime.now().minusHours(60))
                .slaDeadline(LocalDateTime.now().minusHours(8))
                .verificationCase(verifCase)
                .policy(standardPolicy)
                .build();

        when(trackerRepository.findAll()).thenReturn(List.of(t1, t2, t3, t4));

        SlaDashboardSummaryResponse summary = slaService.getSlaDashboardSummary();
        assertNotNull(summary);
        assertEquals(4, summary.getTotalActiveCases());
        assertEquals(1, summary.getOnTrackCount());
        assertEquals(1, summary.getApproachingDeadlineCount());
        assertEquals(1, summary.getOverdueCount());
        assertEquals(1, summary.getEscalatedCount());
    }
}

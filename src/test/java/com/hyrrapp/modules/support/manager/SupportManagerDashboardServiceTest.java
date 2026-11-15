package com.hyrrapp.modules.support.manager;

import com.hyrrapp.modules.support.department.dto.SupportDepartmentDto;
import com.hyrrapp.modules.support.department.service.SupportDepartmentService;
import com.hyrrapp.modules.support.escalation.dto.EscalationInstanceDto;
import com.hyrrapp.modules.support.escalation.dto.EscalationState;
import com.hyrrapp.modules.support.escalation.dto.EscalationTriggerType;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.manager.dto.*;
import com.hyrrapp.modules.support.manager.entity.SupportManagerAlertThresholdEntity;
import com.hyrrapp.modules.support.manager.entity.SupportManagerSavedViewEntity;
import com.hyrrapp.modules.support.manager.repository.SupportManagerAlertThresholdRepository;
import com.hyrrapp.modules.support.manager.repository.SupportManagerSavedViewRepository;
import com.hyrrapp.modules.support.manager.service.impl.SupportManagerDashboardServiceImpl;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachReason;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaBreachRecordDto;
import com.hyrrapp.modules.support.sla.deadline.dto.TicketSlaDeadlineDto;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.sla.deadline.service.SlaDeadlineCalculationService;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
import com.hyrrapp.modules.support.team.dto.SupportTeamMembershipDto;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@DisplayName("Module 53: Support Manager Workspace & Operational Control Dashboard Tests")
class SupportManagerDashboardServiceTest {

    private SupportTicketService ticketService;
    private SupportQueueService queueService;
    private SupportTeamService teamService;
    private SupportDepartmentService departmentService;
    private SlaBreachDetectionService slaBreachService;
    private SlaDeadlineCalculationService slaDeadlineService;
    private EscalationExecutionService escalationService;
    private SupportManagerAlertThresholdRepository thresholdRepository;
    private SupportManagerSavedViewRepository savedViewRepository;

    private SupportManagerDashboardServiceImpl dashboardService;

    @BeforeEach
    void setUp() {
        ticketService = Mockito.mock(SupportTicketService.class);
        queueService = Mockito.mock(SupportQueueService.class);
        teamService = Mockito.mock(SupportTeamService.class);
        departmentService = Mockito.mock(SupportDepartmentService.class);
        slaBreachService = Mockito.mock(SlaBreachDetectionService.class);
        slaDeadlineService = Mockito.mock(SlaDeadlineCalculationService.class);
        escalationService = Mockito.mock(EscalationExecutionService.class);
        thresholdRepository = Mockito.mock(SupportManagerAlertThresholdRepository.class);
        savedViewRepository = Mockito.mock(SupportManagerSavedViewRepository.class);

        // Default empty responses
        when(ticketService.getAllTickets()).thenReturn(Collections.emptyList());
        when(queueService.getAllQueues(any(), any())).thenReturn(Collections.emptyList());
        when(teamService.getTeams(any(), any(), any())).thenReturn(Collections.emptyList());
        when(departmentService.listDepartments(any(), any(), any())).thenReturn(Collections.emptyList());
        when(slaBreachService.listBreaches(any(), any(), any(), any(), any(), anyInt(), anyInt())).thenReturn(Collections.emptyList());
        when(slaDeadlineService.listDeadlines(any(), any(), any(), anyInt(), anyInt())).thenReturn(Collections.emptyList());
        when(escalationService.listEscalations(any(), any(), anyInt(), anyInt())).thenReturn(Collections.emptyList());
        when(thresholdRepository.findByScopeTypeAndScopeId(anyString(), anyString())).thenReturn(Optional.empty());
        when(thresholdRepository.findFirstByScopeTypeOrderByCreatedAtAsc(anyString())).thenReturn(Optional.empty());

        dashboardService = new SupportManagerDashboardServiceImpl(
                ticketService,
                queueService,
                teamService,
                departmentService,
                slaBreachService,
                slaDeadlineService,
                escalationService,
                thresholdRepository,
                savedViewRepository
        );
    }

    @Test
    @DisplayName("AC-01: Summary calculates active, open, in progress, unassigned, breached, and critical counts accurately")
    void testGetDashboardSummary_CalculatesMetricsAccurately() {
        TicketDto t1 = TicketDto.builder().publicReference("TCK-001").status("OPEN").priority("HIGH").assignedAgentId(null).companyId("ACME").build();
        TicketDto t2 = TicketDto.builder().publicReference("TCK-002").status("IN_PROGRESS").priority("CRITICAL").assignedAgentId(101L).companyId("ACME").build();
        TicketDto t3 = TicketDto.builder().publicReference("TCK-003").status("PENDING_CUSTOMER").priority("MEDIUM").assignedAgentId(102L).companyId("ACME").build();
        TicketDto t4 = TicketDto.builder().publicReference("TCK-004").status("RESOLVED").priority("LOW").assignedAgentId(101L).companyId("ACME").build();
        TicketDto t5 = TicketDto.builder().publicReference("TCK-005").status("CLOSED").priority("LOW").assignedAgentId(102L).companyId("ACME").build();

        when(ticketService.getAllTickets()).thenReturn(List.of(t1, t2, t3, t4, t5));

        SlaBreachRecordDto breach = SlaBreachRecordDto.builder()
                .id("BREACH-1")
                .ticketReference("TCK-002")
                .commitmentType(SlaCommitmentType.RESOLUTION)
                .status(BreachStatus.CONFIRMED)
                .build();
        when(slaBreachService.listBreaches(any(), eq(BreachStatus.CONFIRMED), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(breach));

        TicketSlaDeadlineDto approaching = TicketSlaDeadlineDto.builder()
                .id("DEADLINE-1")
                .ticketReference("TCK-001")
                .status(DeadlineStatus.RUNNING)
                .targetMinutes(100)
                .businessMinutesAccumulated(80)
                .remainingBusinessMinutes(20)
                .build();
        when(slaDeadlineService.listDeadlines(eq(DeadlineStatus.RUNNING), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(approaching));

        EscalationInstanceDto escalation = EscalationInstanceDto.builder()
                .id("ESC-1")
                .ticketReference("TCK-002")
                .currentLevelNumber(1)
                .status(EscalationState.ASSIGNED)
                .build();
        when(escalationService.listEscalations(any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(escalation));

        SupportManagerDashboardSummaryDto summary = dashboardService.getDashboardSummary("GLOBAL");

        assertNotNull(summary);
        assertEquals(3, summary.getTotalActiveTickets()); // OPEN, IN_PROGRESS, PENDING_CUSTOMER
        assertEquals(1, summary.getOpenTickets());
        assertEquals(1, summary.getInProgressTickets());
        assertEquals(1, summary.getPendingTickets());
        assertEquals(1, summary.getResolvedTickets());
        assertEquals(1, summary.getClosedTickets());
        assertEquals(1, summary.getUnassignedTickets()); // TCK-001 has assignedAgentId = null
        assertEquals(1, summary.getSlaBreachedTickets()); // TCK-002
        assertEquals(1, summary.getSlaApproachingTickets()); // TCK-001 at 80%
        assertEquals(1, summary.getActiveEscalationsCount()); // TCK-002
        assertEquals(1, summary.getCriticalPriorityUnresolvedCount()); // TCK-002
        assertEquals(1, summary.getHighPriorityUnresolvedCount()); // TCK-001
    }

    @Test
    @DisplayName("AC-02: Scope isolation strictly filters tickets belonging to specific tenant")
    void testGetDashboardSummary_TenantScopeIsolation() {
        TicketDto t1 = TicketDto.builder().publicReference("TCK-001").status("OPEN").companyId("CORP-ALPHA").build();
        TicketDto t2 = TicketDto.builder().publicReference("TCK-002").status("OPEN").companyId("CORP-BETA").build();

        when(ticketService.getAllTickets()).thenReturn(List.of(t1, t2));

        SupportManagerDashboardSummaryDto summary = dashboardService.getDashboardSummary("CORP-ALPHA");

        assertEquals(1, summary.getTotalActiveTickets());
        assertEquals("TENANT", summary.getScopeType());
        assertEquals("CORP-ALPHA", summary.getScopeId());
    }

    @Test
    @DisplayName("AC-03: Team workload overview calculates members, active load, breaches and department names")
    void testGetTeamsOverview_CalculatesWorkloads() {
        SupportDepartmentDto dept = SupportDepartmentDto.builder()
                .departmentId("DEPT-TECH")
                .name("Technical Operations")
                .build();
        when(departmentService.listDepartments(any(), any(), any())).thenReturn(List.of(dept));

        SupportTeamDto team = SupportTeamDto.builder()
                .teamId("STM-TECH-ESCALATIONS")
                .name("Tech Escalations Team")
                .departmentId("DEPT-TECH")
                .managerEmail("lead.tech@hyrrapp.com")
                .build();
        when(teamService.getTeams(any(), any(), any())).thenReturn(List.of(team));
        when(teamService.getTeamMembers(eq("STM-TECH-ESCALATIONS"), eq("ACTIVE")))
                .thenReturn(List.of(new SupportTeamMembershipDto(), new SupportTeamMembershipDto()));

        TicketDto t1 = TicketDto.builder()
                .publicReference("TCK-101")
                .status("IN_PROGRESS")
                .priority("CRITICAL")
                .assignedTeamId("STM-TECH-ESCALATIONS")
                .build();
        when(ticketService.getAllTickets()).thenReturn(List.of(t1));

        SlaBreachRecordDto breach = SlaBreachRecordDto.builder()
                .ticketReference("TCK-101")
                .status(BreachStatus.CONFIRMED)
                .build();
        when(slaBreachService.listBreaches(any(), eq(BreachStatus.CONFIRMED), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(breach));

        List<TeamOperationalSummaryDto> overviews = dashboardService.getTeamsOverview(null, "GLOBAL");

        assertEquals(1, overviews.size());
        TeamOperationalSummaryDto dto = overviews.get(0);
        assertEquals("STM-TECH-ESCALATIONS", dto.getTeamId());
        assertEquals("Technical Operations", dto.getDepartmentName());
        assertEquals(2, dto.getActiveMemberCount());
        assertEquals(1, dto.getAssignedActiveTickets());
        assertEquals(1, dto.getAssignedBreachedTickets());
        assertEquals(1, dto.getAssignedHighPriorityTickets());
    }

    @Test
    @DisplayName("AC-04: Queue overview calculates backlog, unassigned count, and priority distribution")
    void testGetQueuesOverview_CalculatesBacklogs() {
        SupportQueueDto queue = new SupportQueueDto();
        queue.setQueueId("QUEUE-CRITICAL-BUGS");
        queue.setName("Critical Bugs Queue");
        queue.setDepartmentId("DEPT-TECH");
        queue.setEnabled(true);
        queue.setSpecialistRoleRequirement("SPECIALIST");
        when(queueService.getAllQueues(any(), any())).thenReturn(List.of(queue));

        TicketDto t1 = TicketDto.builder()
                .publicReference("TCK-201")
                .status("OPEN")
                .priority("CRITICAL")
                .assignedQueueId("QUEUE-CRITICAL-BUGS")
                .assignedAgentId(null)
                .build();
        TicketDto t2 = TicketDto.builder()
                .publicReference("TCK-202")
                .status("IN_PROGRESS")
                .priority("HIGH")
                .assignedQueueId("QUEUE-CRITICAL-BUGS")
                .assignedAgentId(501L)
                .build();
        when(ticketService.getAllTickets()).thenReturn(List.of(t1, t2));

        List<QueueOperationalSummaryDto> queueOverviews = dashboardService.getQueuesOverview(null, "GLOBAL");

        assertEquals(1, queueOverviews.size());
        QueueOperationalSummaryDto qDto = queueOverviews.get(0);
        assertEquals("QUEUE-CRITICAL-BUGS", qDto.getQueueId());
        assertEquals(2, qDto.getBacklogCount());
        assertEquals(1, qDto.getUnassignedCount());
        assertEquals("SPECIALIST", qDto.getSpecialistRoleRequirement());
        assertTrue(qDto.isEnabled());
        assertEquals(1L, qDto.getPriorityDistribution().get("CRITICAL"));
        assertEquals(1L, qDto.getPriorityDistribution().get("HIGH"));
    }

    @Test
    @DisplayName("AC-05: Attention items prioritize urgent actions (CRITICAL > HIGH > MEDIUM)")
    void testGetAttentionItems_PrioritizesBySeverity() {
        TicketDto t1 = TicketDto.builder().publicReference("TCK-BREACH").status("OPEN").priority("HIGH").subject("Database timeout").build();
        TicketDto t2 = TicketDto.builder().publicReference("TCK-ESC").status("IN_PROGRESS").priority("CRITICAL").subject("Production outage").build();
        TicketDto t3 = TicketDto.builder().publicReference("TCK-UNASSIGNED").status("OPEN").priority("MEDIUM").subject("Billing question").assignedAgentId(null).build();

        when(ticketService.getAllTickets()).thenReturn(List.of(t1, t2, t3));

        SlaBreachRecordDto breach = SlaBreachRecordDto.builder()
                .id("B-1")
                .ticketReference("TCK-BREACH")
                .deadline(Instant.now().minusSeconds(600))
                .overdueMinutes(10L)
                .breachReason(BreachReason.RESOLUTION_DEADLINE_EXCEEDED)
                .status(BreachStatus.CONFIRMED)
                .build();
        when(slaBreachService.listBreaches(any(), eq(BreachStatus.CONFIRMED), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(breach));

        EscalationInstanceDto esc = EscalationInstanceDto.builder()
                .id("E-1")
                .ticketReference("TCK-ESC")
                .currentLevelNumber(2)
                .status(EscalationState.ESCALATED)
                .triggerType(EscalationTriggerType.CRITICAL_SEVERITY)
                .triggerReason("Executive escalation")
                .build();
        when(escalationService.listEscalations(any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(esc));

        List<ManagerAttentionItemDto> items = dashboardService.getAttentionItems(null, null, null, "GLOBAL");

        assertTrue(items.size() >= 3);
        // First items must have severity CRITICAL
        assertEquals("CRITICAL", items.get(0).getSeverity());
        assertEquals("CRITICAL", items.get(1).getSeverity());
    }

    @Test
    @DisplayName("AC-06: Attention items filter by attention item type")
    void testGetAttentionItems_FilterByType() {
        TicketDto t1 = TicketDto.builder().publicReference("TCK-BREACH").status("OPEN").priority("HIGH").build();
        when(ticketService.getAllTickets()).thenReturn(List.of(t1));

        SlaBreachRecordDto breach = SlaBreachRecordDto.builder()
                .id("B-1")
                .ticketReference("TCK-BREACH")
                .status(BreachStatus.CONFIRMED)
                .build();
        when(slaBreachService.listBreaches(any(), eq(BreachStatus.CONFIRMED), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(breach));

        List<ManagerAttentionItemDto> breachItems = dashboardService.getAttentionItems(null, null, AttentionItemType.SLA_BREACH, "GLOBAL");

        assertEquals(1, breachItems.size());
        assertEquals(AttentionItemType.SLA_BREACH, breachItems.get(0).getItemType());
        assertEquals("TCK-BREACH", breachItems.get(0).getTicketReference());
    }

    @Test
    @DisplayName("AC-07: Alert threshold retrieval returns default global when no custom entity exists")
    void testGetAlertThresholds_ReturnsDefaultFallback() {
        when(thresholdRepository.findByScopeTypeAndScopeId("GLOBAL", "GLOBAL")).thenReturn(Optional.empty());

        ManagerAlertThresholdDto threshold = dashboardService.getAlertThresholds("GLOBAL", "GLOBAL");

        assertNotNull(threshold);
        assertEquals(30, threshold.getMaxUnassignedMinutes());
        assertEquals(75, threshold.getBreachWarningPercentage());
        assertEquals(25, threshold.getBacklogWarningThreshold());
    }

    @Test
    @DisplayName("AC-08: Update alert threshold updates values and persists")
    void testUpdateAlertThresholds_SavesAndReturns() {
        SupportManagerAlertThresholdEntity existing = SupportManagerAlertThresholdEntity.builder()
                .thresholdId("THRESH-GLOBAL-DEFAULT")
                .scopeType("GLOBAL")
                .scopeId("GLOBAL")
                .maxUnassignedMinutes(30)
                .breachWarningPercentage(75)
                .backlogWarningThreshold(25)
                .criticalResolutionMinutes(120)
                .build();

        when(thresholdRepository.findByScopeTypeAndScopeId("GLOBAL", "GLOBAL")).thenReturn(Optional.of(existing));
        when(thresholdRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateManagerThresholdRequest req = UpdateManagerThresholdRequest.builder()
                .maxUnassignedMinutes(45)
                .breachWarningPercentage(80)
                .backlogWarningThreshold(30)
                .build();

        ManagerAlertThresholdDto updated = dashboardService.updateAlertThresholds("GLOBAL", "GLOBAL", req, "admin@hyrrapp.com");

        assertNotNull(updated);
        assertEquals(45, updated.getMaxUnassignedMinutes());
        assertEquals(80, updated.getBreachWarningPercentage());
        assertEquals(30, updated.getBacklogWarningThreshold());
        assertEquals("admin@hyrrapp.com", updated.getUpdatedBy());
    }

    @Test
    @DisplayName("AC-09: Saved views create and list operations")
    void testSavedViews_CreateAndList() {
        CreateManagerSavedViewRequest req = CreateManagerSavedViewRequest.builder()
                .viewName("Critical Tech Outages")
                .departmentFilter("DEPT-TECH")
                .priorityFilter("CRITICAL")
                .isDefault(true)
                .build();

        when(savedViewRepository.findByManagerUserIdAndIsDefaultTrue(999L)).thenReturn(Optional.empty());
        when(savedViewRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ManagerSavedViewDto created = dashboardService.createSavedView(999L, req);

        assertNotNull(created);
        assertEquals("Critical Tech Outages", created.getViewName());
        assertEquals("DEPT-TECH", created.getDepartmentFilter());
        assertEquals("CRITICAL", created.getPriorityFilter());
        assertTrue(created.isDefault());

        SupportManagerSavedViewEntity entity = SupportManagerSavedViewEntity.builder()
                .viewId(created.getViewId())
                .managerUserId(999L)
                .viewName("Critical Tech Outages")
                .isDefault(true)
                .build();
        when(savedViewRepository.findByManagerUserIdOrderByCreatedAtDesc(999L)).thenReturn(List.of(entity));

        List<ManagerSavedViewDto> list = dashboardService.getSavedViews(999L);
        assertEquals(1, list.size());
        assertEquals("Critical Tech Outages", list.get(0).getViewName());
    }

    @Test
    @DisplayName("AC-10: Saved view delete only allows owner manager to delete")
    void testSavedViews_Delete() {
        SupportManagerSavedViewEntity entity = SupportManagerSavedViewEntity.builder()
                .viewId("VIEW-123")
                .managerUserId(999L)
                .viewName("My View")
                .build();
        when(savedViewRepository.findByViewId("VIEW-123")).thenReturn(Optional.of(entity));

        dashboardService.deleteSavedView("VIEW-123", 999L);

        Mockito.verify(savedViewRepository, Mockito.times(1)).delete(entity);
    }
}

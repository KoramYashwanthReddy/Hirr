package com.hyrrapp.modules.support.workload;

import com.hyrrapp.modules.support.assignment.dto.AssignTicketRequest;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.department.service.SupportDepartmentService;
import com.hyrrapp.modules.support.queue.dto.QueueMembershipDto;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.dto.*;
import com.hyrrapp.modules.support.workload.entity.SupportRoutingDecisionEntity;
import com.hyrrapp.modules.support.workload.entity.SupportRoutingPolicyEntity;
import com.hyrrapp.modules.support.workload.repository.SupportRoutingDecisionRepository;
import com.hyrrapp.modules.support.workload.repository.SupportRoutingPolicyRepository;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import com.hyrrapp.modules.support.workload.service.AgentSkillService;
import com.hyrrapp.modules.support.workload.service.AgentWorkloadService;
import com.hyrrapp.modules.support.workload.service.impl.CapacityPlanningServiceImpl;
import com.hyrrapp.modules.support.workload.service.impl.SkillBasedRoutingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WorkloadBalancingServiceTest {

    private SupportRoutingPolicyRepository policyRepository;
    private SupportRoutingDecisionRepository decisionRepository;
    private SupportTicketService ticketService;
    private SupportQueueService queueService;
    private SupportTeamService teamService;
    private SupportDepartmentService departmentService;
    private AgentAvailabilityService availabilityService;
    private AgentSkillService skillService;
    private AgentWorkloadService workloadService;
    private SupportAssignmentService assignmentService;

    private SkillBasedRoutingServiceImpl routingService;
    private CapacityPlanningServiceImpl capacityService;

    @BeforeEach
    void setUp() {
        policyRepository = mock(SupportRoutingPolicyRepository.class);
        decisionRepository = mock(SupportRoutingDecisionRepository.class);
        ticketService = mock(SupportTicketService.class);
        queueService = mock(SupportQueueService.class);
        teamService = mock(SupportTeamService.class);
        departmentService = mock(SupportDepartmentService.class);
        availabilityService = mock(AgentAvailabilityService.class);
        skillService = mock(AgentSkillService.class);
        workloadService = mock(AgentWorkloadService.class);
        assignmentService = mock(SupportAssignmentService.class);

        routingService = new SkillBasedRoutingServiceImpl(
                policyRepository,
                decisionRepository,
                ticketService,
                queueService,
                teamService,
                departmentService,
                availabilityService,
                skillService,
                workloadService,
                assignmentService
        );

        capacityService = new CapacityPlanningServiceImpl(
                availabilityService,
                skillService,
                workloadService,
                ticketService,
                queueService,
                teamService,
                departmentService
        );
    }

    private AgentAvailabilityDto createAvailability(Long userId, String name, String email, String role, String status, int maxCap, int activeTickets) {
        AgentAvailabilityDto a = new AgentAvailabilityDto();
        a.setUserId(userId);
        a.setDisplayName(name);
        a.setEmail(email);
        a.setRole(role);
        a.setStatus(status);
        a.setMaxCapacity(maxCap);
        a.setActiveTicketsCount(activeTickets);
        a.setRemainingCapacity(Math.max(0, maxCap - activeTickets));
        return a;
    }

    private AgentSkillDto createSkill(Long id, Long userId, String code, String name, String proficiency) {
        AgentSkillDto s = new AgentSkillDto();
        s.setId(id);
        s.setAgentUserId(userId);
        s.setSkillCode(code);
        s.setSkillName(name);
        s.setProficiencyLevel(proficiency);
        s.setVerificationStatus("VERIFIED");
        return s;
    }

    @Test
    @DisplayName("CapacityPlanningService: Aggregates enterprise capacity overview with real agent workloads and utilization")
    void testGetCapacityOverviewAggregation() {
        AgentAvailabilityDto agent1 = createAvailability(101L, "Alice Tech", "alice@example.com", "TECHNICAL_SUPPORT_SPECIALIST", "AVAILABLE", 5, 2);
        AgentAvailabilityDto agent2 = createAvailability(102L, "Bob Billing", "bob@example.com", "BILLING_SUPPORT_SPECIALIST", "BUSY", 4, 4);

        when(availabilityService.getAllAgentAvailabilities(any())).thenReturn(List.of(agent1, agent2));

        AgentWorkloadDto wl1 = new AgentWorkloadDto(101L, "Alice Tech", "alice@example.com", "TECHNICAL_SUPPORT_SPECIALIST", "GLOBAL", "AVAILABLE", null, 5, 2, 3, 40.0, Map.of(), Map.of(), List.of("QUEUE-TECH"), List.of());
        AgentWorkloadDto wl2 = new AgentWorkloadDto(102L, "Bob Billing", "bob@example.com", "BILLING_SUPPORT_SPECIALIST", "GLOBAL", "BUSY", null, 4, 4, 0, 100.0, Map.of(), Map.of(), List.of("QUEUE-BILLING"), List.of());

        when(workloadService.getAgentWorkload(101L)).thenReturn(wl1);
        when(workloadService.getAgentWorkload(102L)).thenReturn(wl2);

        TicketDto unassignedTicket = TicketDto.builder().id(1L).publicReference("TCK-101").status("OPEN").assignedAgentId(null).build();
        when(ticketService.getAllTickets()).thenReturn(List.of(unassignedTicket));

        SupportQueueDto q1 = new SupportQueueDto();
        q1.setQueueId("QUEUE-TECH");
        q1.setName("Technical Escalations");
        q1.setDepartmentId("DEPT-TECH");
        when(queueService.getAllQueues(any(), any())).thenReturn(List.of(q1));

        CapacityPlanningSummaryDto summary = capacityService.getCapacityOverview(null);

        assertNotNull(summary);
        assertEquals(2, summary.getTotalActiveAgents());
        assertEquals(1, summary.getAvailableAgents());
        assertEquals(1, summary.getBusyAgents());
        assertEquals(9, summary.getTotalConfiguredCapacity()); // 5 + 4
        assertEquals(6, summary.getTotalActiveWorkload()); // 2 + 4
        assertEquals(1, summary.getOverloadedAgentsCount()); // Bob is 100%
        assertEquals(1, summary.getUnassignedBacklogCount());
    }

    @Test
    @DisplayName("CapacityPlanningService: Identifies specialist capacity shortages when queue backlog exceeds active capacity")
    void testGetQueueCapacityShortages() {
        SupportQueueDto queue = new SupportQueueDto();
        queue.setQueueId("QUEUE-CRITICAL");
        queue.setName("Critical Incidents");
        queue.setDepartmentId("DEPT-TECH");

        when(queueService.getAllQueues(any(), any())).thenReturn(List.of(queue));

        // Queue has 10 unassigned tickets
        List<TicketDto> tickets = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            tickets.add(TicketDto.builder().id((long) i).assignedQueueId("QUEUE-CRITICAL").assignedAgentId(null).status("OPEN").build());
        }
        when(ticketService.getAllTickets()).thenReturn(tickets);

        // Queue has 1 agent with capacity 2 (2 < 10 -> shortage)
        AgentAvailabilityDto agent = createAvailability(101L, "Specialist", "agent@example.com", "TECH", "AVAILABLE", 2, 2);
        QueueMembershipDto member = new QueueMembershipDto();
        member.setUserId(101L);
        member.setQueueId("QUEUE-CRITICAL");

        when(queueService.getQueueMembers("QUEUE-CRITICAL")).thenReturn(List.of(member));
        when(availabilityService.getAgentAvailability(101L)).thenReturn(agent);

        List<QueueCapacityOverviewDto> shortages = capacityService.getCapacityShortages(null);

        assertNotNull(shortages);
        assertFalse(shortages.isEmpty());
        assertTrue(shortages.get(0).isCapacityShortage());
        assertEquals(10, shortages.get(0).getWaitingBacklogCount());
    }

    @Test
    @DisplayName("SkillBasedRoutingService: Deterministic candidate evaluation, skill proficiency matching and ranking")
    void testPreviewRoutingWithSkillAndWorkloadBalancing() {
        TicketDto ticket = TicketDto.builder()
                .id(1L)
                .publicReference("TCK-999")
                .subject("Payment Gateway Timeout Exception")
                .priority("HIGH")
                .assignedQueueId("QUEUE-BILLING-FINANCE")
                .build();

        when(ticketService.findTicketByReference("TCK-999")).thenReturn(Optional.of(ticket));

        SupportRoutingPolicyEntity policy = SupportRoutingPolicyEntity.builder()
                .policyId("POL-BILLING-OPERATIONS")
                .name("Billing & Payments Specialist Policy")
                .queueId("QUEUE-BILLING-FINANCE")
                .requiredSkills("SKILL-BILLING-PAYMENTS")
                .minimumProficiency("INTERMEDIATE")
                .maxUtilizationThreshold(85)
                .matchUrgencyPriority(true)
                .active(true)
                .build();

        when(policyRepository.findFirstByQueueIdAndActiveTrue("QUEUE-BILLING-FINANCE")).thenReturn(Optional.of(policy));

        // Candidate 1: Verified skill, lower utilization (Alice: 20% utilization)
        AgentAvailabilityDto aliceAvail = createAvailability(101L, "Alice Expert", "alice@example.com", "BILLING_SPECIALIST", "AVAILABLE", 5, 1);
        AgentSkillDto aliceSkill = createSkill(1L, 101L, "SKILL-BILLING-PAYMENTS", "Billing & Payments", "ADVANCED");
        AgentWorkloadDto aliceWl = new AgentWorkloadDto(101L, "Alice Expert", "alice@example.com", "BILLING_SPECIALIST", "GLOBAL", "AVAILABLE", null, 5, 1, 4, 20.0, Map.of(), Map.of(), List.of("QUEUE-BILLING-FINANCE"), List.of(aliceSkill));

        // Candidate 2: Verified skill, higher utilization (Bob: 80% utilization)
        AgentAvailabilityDto bobAvail = createAvailability(102L, "Bob Junior", "bob@example.com", "BILLING_SPECIALIST", "AVAILABLE", 5, 4);
        AgentSkillDto bobSkill = createSkill(2L, 102L, "SKILL-BILLING-PAYMENTS", "Billing & Payments", "INTERMEDIATE");
        AgentWorkloadDto bobWl = new AgentWorkloadDto(102L, "Bob Junior", "bob@example.com", "BILLING_SPECIALIST", "GLOBAL", "AVAILABLE", null, 5, 4, 1, 80.0, Map.of(), Map.of(), List.of("QUEUE-BILLING-FINANCE"), List.of(bobSkill));

        when(availabilityService.getAllAgentAvailabilities(any())).thenReturn(List.of(aliceAvail, bobAvail));
        when(skillService.getAgentSkills(101L)).thenReturn(List.of(aliceSkill));
        when(skillService.getAgentSkills(102L)).thenReturn(List.of(bobSkill));
        when(workloadService.getAgentWorkload(101L)).thenReturn(aliceWl);
        when(workloadService.getAgentWorkload(102L)).thenReturn(bobWl);

        RoutingPreviewRequest previewReq = RoutingPreviewRequest.builder()
                .ticketReference("TCK-999")
                .build();

        RoutingPreviewResultDto previewResult = routingService.previewRouting(previewReq, null);

        assertNotNull(previewResult);
        assertEquals("ASSIGNED", previewResult.getRecommendedOutcome());
        assertEquals("POL-BILLING-OPERATIONS", previewResult.getApplicablePolicyId());
        assertNotNull(previewResult.getTopCandidate());

        // Alice must be ranked top due to higher proficiency and lower utilization
        assertEquals(101L, previewResult.getTopCandidate().getAgentUserId());
        assertTrue(previewResult.getTopCandidate().getOverallScore() > previewResult.getRankedCandidates().get(1).getOverallScore());
    }

    @Test
    @DisplayName("SkillBasedRoutingService: Routing preview is strictly non-mutating (does not assign ticket or save decisions)")
    void testPreviewRoutingNonMutatingContract() {
        TicketDto ticket = TicketDto.builder().id(1L).publicReference("TCK-PREVIEW-01").status("OPEN").build();
        when(ticketService.findTicketByReference("TCK-PREVIEW-01")).thenReturn(Optional.of(ticket));
        when(availabilityService.getAllAgentAvailabilities(any())).thenReturn(Collections.emptyList());

        RoutingPreviewRequest req = RoutingPreviewRequest.builder().ticketReference("TCK-PREVIEW-01").build();
        routingService.previewRouting(req, null);

        // Verify zero mutations on tickets or decision tables
        verify(assignmentService, never()).assignTicket(anyString(), any(), anyLong(), anyString());
        verify(decisionRepository, never()).save(any());
    }

    @Test
    @DisplayName("SkillBasedRoutingService: Transactional executeRouting delegates to SupportAssignmentService and persists decision audit")
    void testExecuteRoutingIntegration() {
        TicketDto ticket = TicketDto.builder()
                .id(1L)
                .publicReference("TCK-EXEC-01")
                .subject("Database Connection Failure")
                .status("OPEN")
                .assignedQueueId("QUEUE-TECH")
                .build();

        when(ticketService.findTicketByReference("TCK-EXEC-01")).thenReturn(Optional.of(ticket));

        SupportRoutingPolicyEntity policy = SupportRoutingPolicyEntity.builder()
                .policyId("POL-TECH-ESCALATIONS")
                .name("Technical Escalations")
                .queueId("QUEUE-TECH")
                .requiredSkills("")
                .minimumProficiency("BEGINNER")
                .maxUtilizationThreshold(90)
                .active(true)
                .build();

        when(policyRepository.findFirstByQueueIdAndActiveTrue("QUEUE-TECH")).thenReturn(Optional.of(policy));

        AgentAvailabilityDto techAgent = createAvailability(201L, "Lead Engineer", "lead@example.com", "TECH_LEAD", "AVAILABLE", 5, 1);
        AgentWorkloadDto techWl = new AgentWorkloadDto(201L, "Lead Engineer", "lead@example.com", "TECH_LEAD", "GLOBAL", "AVAILABLE", null, 5, 1, 4, 20.0, Map.of(), Map.of(), List.of("QUEUE-TECH"), List.of());

        when(availabilityService.getAllAgentAvailabilities(any())).thenReturn(List.of(techAgent));
        when(skillService.getAgentSkills(201L)).thenReturn(Collections.emptyList());
        when(workloadService.getAgentWorkload(201L)).thenReturn(techWl);

        ExecuteRoutingResultDto result = routingService.executeRouting("TCK-EXEC-01", "manager@example.com", null);

        assertNotNull(result);
        assertEquals("ASSIGNED", result.getOutcome());
        assertEquals(201L, result.getAssignedAgentId());
        assertEquals("lead@example.com", result.getAssignedAgentEmail());

        // Verify assignmentService.assignTicket was called
        verify(assignmentService, times(1)).assignTicket(eq("TCK-EXEC-01"), any(AssignTicketRequest.class), eq(1L), eq("manager@example.com"));

        // Verify decisionRepository.save was called
        ArgumentCaptor<SupportRoutingDecisionEntity> captor = ArgumentCaptor.forClass(SupportRoutingDecisionEntity.class);
        verify(decisionRepository, times(1)).save(captor.capture());
        SupportRoutingDecisionEntity savedDecision = captor.getValue();
        assertEquals("TCK-EXEC-01", savedDecision.getTicketReference());
        assertEquals(201L, savedDecision.getSelectedAgentId());
        assertEquals("POL-TECH-ESCALATIONS", savedDecision.getPolicyId());
    }

    @Test
    @DisplayName("SkillBasedRoutingService: Routing policy lifecycle CRUD and status updates")
    void testPolicyLifecycleManagement() {
        SupportRoutingPolicyEntity existing = SupportRoutingPolicyEntity.builder()
                .id(10L)
                .policyId("POL-TEST-01")
                .name("Old Test Policy")
                .active(true)
                .build();

        when(policyRepository.findByPolicyId("POL-TEST-01")).thenReturn(Optional.of(existing));
        when(policyRepository.save(any(SupportRoutingPolicyEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Update status to deactivated
        Optional<RoutingPolicyDto> updated = routingService.updatePolicyStatus("POL-TEST-01", false, "admin@hyrrapp.com");

        assertTrue(updated.isPresent());
        assertFalse(updated.get().isActive());
        verify(policyRepository, times(1)).save(existing);
    }
}

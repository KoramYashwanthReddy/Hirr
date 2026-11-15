package com.hyrrapp.modules.support.analytics.performance;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.support.analytics.performance.dto.*;
import com.hyrrapp.modules.support.analytics.performance.service.impl.SupportPerformanceAnalyticsServiceImpl;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportPerformanceAnalyticsServiceTest {

    @Mock
    private SupportTicketService ticketService;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportPerformanceAnalyticsServiceImpl performanceService;
    private SupportSecurityEvaluator securityEvaluator;

    private Instant now;
    private List<TicketDto> canonicalTickets;

    @BeforeEach
    void setUp() {
        performanceService = new SupportPerformanceAnalyticsServiceImpl(ticketService);
        performanceService.init();

        securityEvaluator = new SupportSecurityEvaluator(authorizationService, ticketService, null, null);

        now = Instant.now();
        canonicalTickets = new ArrayList<>();

        // Ticket 1: Assigned to Agent 101, Team ALPHA, Queue Q-TECH, Acme
        canonicalTickets.add(TicketDto.builder()
                .id(1L)
                .publicReference("HIRR-TCK-101")
                .subject("Database deadlocks")
                .status("OPEN")
                .priority("HIGH")
                .categoryName("Database")
                .companyId("COMP-ACME")
                .assignedAgentId(101L)
                .assignedAgentName("Alice Specialist")
                .assignedAgentEmail("alice@hyrrapp.com")
                .assignedTeamId("TEAM-ALPHA")
                .assignedTeamName("Team Alpha")
                .assignedQueueId("Q-TECH")
                .assignedQueueName("Technical Operations")
                .createdAt(now.minus(12, ChronoUnit.HOURS))
                .build());

        // Ticket 2: Assigned to Agent 101, Team ALPHA, Queue Q-TECH, Resolved (duration 180m)
        canonicalTickets.add(TicketDto.builder()
                .id(2L)
                .publicReference("HIRR-TCK-102")
                .subject("Cache connection timeout")
                .status("RESOLVED")
                .priority("NORMAL")
                .categoryName("Infrastructure")
                .companyId("COMP-ACME")
                .assignedAgentId(101L)
                .assignedAgentName("Alice Specialist")
                .assignedAgentEmail("alice@hyrrapp.com")
                .assignedTeamId("TEAM-ALPHA")
                .assignedTeamName("Team Alpha")
                .assignedQueueId("Q-TECH")
                .assignedQueueName("Technical Operations")
                .createdAt(now.minus(5, ChronoUnit.HOURS))
                .resolvedAt(now.minus(2, ChronoUnit.HOURS)) // 3 hours = 180 min
                .build());

        // Ticket 3: Assigned to Agent 102, Team ALPHA, Queue Q-TECH, In Progress
        canonicalTickets.add(TicketDto.builder()
                .id(3L)
                .publicReference("HIRR-TCK-103")
                .subject("Network latency spikes")
                .status("IN_PROGRESS")
                .priority("CRITICAL")
                .categoryName("Network")
                .companyId("COMP-ACME")
                .assignedAgentId(102L)
                .assignedAgentName("Bob Engineer")
                .assignedAgentEmail("bob@hyrrapp.com")
                .assignedTeamId("TEAM-ALPHA")
                .assignedTeamName("Team Alpha")
                .assignedQueueId("Q-TECH")
                .assignedQueueName("Technical Operations")
                .createdAt(now.minus(36, ChronoUnit.HOURS)) // 24-48h bucket
                .build());

        // Ticket 4: Unassigned in Queue Q-BILL, Team BETA, Pending
        canonicalTickets.add(TicketDto.builder()
                .id(4L)
                .publicReference("HIRR-TCK-104")
                .subject("Billing refund query")
                .status("PENDING")
                .priority("NORMAL")
                .categoryName("Billing")
                .companyId("COMP-ACME")
                .assignedAgentId(null) // Unassigned
                .assignedTeamId("TEAM-BETA")
                .assignedTeamName("Team Beta")
                .assignedQueueId("Q-BILL")
                .assignedQueueName("Billing Tier 1")
                .createdAt(now.minus(4, ChronoUnit.DAYS)) // 3-7d bucket
                .build());

        // Ticket 5: Assigned to Agent 103, Team BETA, Company BETA (Cross-tenant test)
        canonicalTickets.add(TicketDto.builder()
                .id(5L)
                .publicReference("HIRR-TCK-105")
                .subject("Cross tenant ticket")
                .status("OPEN")
                .priority("LOW")
                .categoryName("General")
                .companyId("COMP-OTHER")
                .assignedAgentId(103L)
                .assignedAgentName("Charlie Tech")
                .assignedAgentEmail("charlie@other.com")
                .assignedTeamId("TEAM-BETA")
                .assignedQueueId("Q-BILL")
                .createdAt(now.minus(2, ChronoUnit.HOURS))
                .build());

        lenient().when(ticketService.getAllTickets()).thenReturn(canonicalTickets);
    }

    @Test
    @DisplayName("Test 1: Agent performance metrics, workload, throughput, and duration")
    void testAgentPerformanceMetrics() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        List<AgentPerformanceDto> agents = performanceService.getAgentPerformance(filter, null, "COMP-ACME");
        assertNotNull(agents);
        assertFalse(agents.isEmpty());

        AgentPerformanceDto alice = agents.stream()
                .filter(a -> Long.valueOf(101L).equals(a.getAgentId()))
                .findFirst()
                .orElse(null);

        assertNotNull(alice);
        assertEquals(1, alice.getCurrentAssignedCount(), "Alice has 1 active ticket (Ticket 1, since Ticket 2 is resolved)");
        assertEquals(1, alice.getOpenTickets());
        assertEquals(1, alice.getHighPriorityCount());
        assertEquals(1, alice.getTicketsResolvedInPeriod(), "Ticket 2 was resolved in period");
        assertEquals(180.0, alice.getAvgResolutionDurationMinutes(), 0.1);
        assertEquals(180.0, alice.getMedianResolutionDurationMinutes(), 0.1);
        assertEquals(1, alice.getAgingBuckets().get("LESS_THAN_24H"));
    }

    @Test
    @DisplayName("Test 2: Agent detail report retrieval")
    void testAgentDetailRetrieval() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        AgentDetailPerformanceDto detail = performanceService.getAgentDetail(101L, filter, "COMP-ACME");
        assertNotNull(detail);
        assertNotNull(detail.getSummary());
        assertEquals("Alice Specialist", detail.getSummary().getAgentName());
        assertFalse(detail.getRecentAssignedTickets().isEmpty());
    }

    @Test
    @DisplayName("Test 3: Team performance backlog and member workload distribution")
    void testTeamPerformance() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        List<TeamPerformanceDto> teams = performanceService.getTeamPerformance(filter, "COMP-ACME");
        assertNotNull(teams);

        TeamPerformanceDto alpha = teams.stream()
                .filter(t -> "TEAM-ALPHA".equalsIgnoreCase(t.getTeamId()))
                .findFirst()
                .orElse(null);

        assertNotNull(alpha);
        assertEquals(2, alpha.getCurrentBacklog(), "Active backlog: Ticket 1 (Alice) + Ticket 3 (Bob)");
        assertEquals(1, alpha.getTicketsResolvedInPeriod(), "Ticket 2 resolved in period");
        assertEquals(1, alpha.getMemberWorkloadDistribution().get("Alice Specialist"));
        assertEquals(1, alpha.getMemberWorkloadDistribution().get("Bob Engineer"));
    }

    @Test
    @DisplayName("Test 4: Team detail retrieval")
    void testTeamDetail() {
        AnalyticsFilterRequest filter = new AnalyticsFilterRequest();
        TeamDetailPerformanceDto detail = performanceService.getTeamDetail("TEAM-ALPHA", filter, "COMP-ACME");
        assertNotNull(detail);
        assertEquals("Team Alpha", detail.getSummary().getTeamName());
    }

    @Test
    @DisplayName("Test 5: Queue performance unassigned count and intake vs completion")
    void testQueuePerformance() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        List<QueuePerformanceDto> queues = performanceService.getQueuePerformance(filter, "COMP-ACME");
        assertNotNull(queues);

        QueuePerformanceDto billingQueue = queues.stream()
                .filter(q -> "Q-BILL".equalsIgnoreCase(q.getQueueId()))
                .findFirst()
                .orElse(null);

        assertNotNull(billingQueue);
        assertEquals(1, billingQueue.getCurrentBacklog());
        assertEquals(1, billingQueue.getUnassignedCount(), "Ticket 4 has assignedAgentId = null");
    }

    @Test
    @DisplayName("Test 6: Queue detail retrieval")
    void testQueueDetail() {
        AnalyticsFilterRequest filter = new AnalyticsFilterRequest();
        QueueDetailPerformanceDto detail = performanceService.getQueueDetail("Q-BILL", filter, "COMP-ACME");
        assertNotNull(detail);
        assertFalse(detail.getUnassignedTickets().isEmpty());
        assertEquals("HIRR-TCK-104", detail.getUnassignedTickets().get(0).getPublicReference());
    }

    @Test
    @DisplayName("Test 7: Department performance metrics and team contributions")
    void testDepartmentPerformance() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        List<DepartmentPerformanceDto> depts = performanceService.getDepartmentPerformance(filter, "COMP-ACME");
        assertNotNull(depts);
        assertFalse(depts.isEmpty());

        DepartmentPerformanceDto dept = depts.get(0);
        assertEquals(3, dept.getTotalActiveBacklog(), "3 active tickets in Acme");
        assertTrue(dept.getTeamContribution().containsKey("Team Alpha"));
    }

    @Test
    @DisplayName("Test 8: Performance comparison across agents")
    void testPerformanceComparisonAgents() {
        PerformanceComparisonRequest request = PerformanceComparisonRequest.builder()
                .entityType("AGENT")
                .entityIds(List.of("101", "102"))
                .preset("LAST_30_DAYS")
                .build();

        PerformanceComparisonResponse response = performanceService.comparePerformance(request, "COMP-ACME");
        assertNotNull(response);
        assertEquals("AGENT", response.getEntityType());
        assertEquals(2, response.getComparisonItems().size());

        PerformanceComparisonResponse.ComparisonRowDto aliceRow = response.getComparisonItems().stream()
                .filter(r -> "101".equals(r.getEntityId()))
                .findFirst()
                .orElse(null);

        assertNotNull(aliceRow);
        assertEquals(1, aliceRow.getWorkloadCount());
        assertEquals(1, aliceRow.getThroughputCount());
        assertEquals(180.0, aliceRow.getAvgDurationMinutes(), 0.1);
    }

    @Test
    @DisplayName("Test 9: Tenant isolation enforcement prevents cross-tenant access")
    void testTenantIsolationEnforcement() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .companyId("COMP-OTHER")
                .build();

        assertThrows(BadRequestException.class, () ->
                performanceService.getAgentPerformance(filter, null, "COMP-ACME")
        );
    }

    @Test
    @DisplayName("Test 10: Support Security Evaluator performance permissions")
    void testSupportSecurityEvaluatorPermissions() {
        UserPrincipal admin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        UserPrincipal auditor = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        UserPrincipal agent = UserPrincipal.builder()
                .id(3L)
                .email("agent@acme.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        // Admin has all performance view privileges
        assertTrue(securityEvaluator.canViewAgentPerformance(admin));
        assertTrue(securityEvaluator.canViewTeamPerformance(admin));
        assertTrue(securityEvaluator.canViewQueuePerformance(admin));
        assertTrue(securityEvaluator.canViewDepartmentPerformance(admin));
        assertTrue(securityEvaluator.canViewPerformanceComparison(admin));

        // Auditor has read-only performance view privileges
        assertTrue(securityEvaluator.canViewAgentPerformance(auditor));
        assertTrue(securityEvaluator.canViewTeamPerformance(auditor));
        assertTrue(securityEvaluator.canViewQueuePerformance(auditor));
        assertTrue(securityEvaluator.canViewDepartmentPerformance(auditor));
        assertTrue(securityEvaluator.canViewPerformanceComparison(auditor));

        // Base agent does not have managerial performance comparison access
        assertFalse(securityEvaluator.canViewPerformanceComparison(agent));
    }
}


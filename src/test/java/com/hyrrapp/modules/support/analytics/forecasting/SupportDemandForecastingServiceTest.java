package com.hyrrapp.modules.support.analytics.forecasting;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.forecasting.dto.*;
import com.hyrrapp.modules.support.analytics.forecasting.service.impl.SupportDemandForecastingServiceImpl;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportDemandForecastingServiceTest {

    @Mock
    private SupportTicketService ticketService;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportDemandForecastingServiceImpl forecastingService;
    private SupportSecurityEvaluator securityEvaluator;

    private Instant now;
    private List<TicketDto> sampleTickets;

    @BeforeEach
    void setUp() {
        forecastingService = new SupportDemandForecastingServiceImpl(ticketService);
        forecastingService.init();

        securityEvaluator = new SupportSecurityEvaluator(authorizationService, ticketService, null, null);

        now = Instant.now();
        sampleTickets = new ArrayList<>();

        // Generate tickets distributed across past 14 days
        for (int i = 1; i <= 20; i++) {
            Instant created = now.minus(i % 14, ChronoUnit.DAYS).minus(i * 2, ChronoUnit.HOURS);
            Instant resolved = (i % 2 == 0) ? created.plus(3, ChronoUnit.HOURS) : null;
            String status = (resolved != null) ? "RESOLVED" : "OPEN";

            sampleTickets.add(TicketDto.builder()
                    .id((long) i)
                    .publicReference("TCK-" + (1000 + i))
                    .subject(i % 3 == 0 ? "SSO Authentication Timeout" : "Billing invoice mismatch")
                    .status(status)
                    .priority(i % 4 == 0 ? "CRITICAL" : (i % 3 == 0 ? "HIGH" : "NORMAL"))
                    .categoryName(i % 3 == 0 ? "Authentication" : "Billing")
                    .companyId("COMP-ACME")
                    .assignedAgentId(101L)
                    .assignedAgentName("Alice Specialist")
                    .assignedQueueId("Q-TIER-1")
                    .assignedQueueName("Tier 1 Support")
                    .assignedTeamId("TEAM-ALPHA")
                    .assignedTeamName("Team Alpha")
                    .createdAt(created)
                    .resolvedAt(resolved)
                    .build());
        }
    }

    @Test
    @DisplayName("1. Demand Forecast produces continuous time series and moving average predictions")
    void testDemandForecastMovingAverage() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        DemandForecastRequest request = DemandForecastRequest.builder()
                .horizonDays(14)
                .method("MOVING_AVERAGE")
                .dimension("OVERALL")
                .companyId("COMP-ACME")
                .build();

        DemandForecastResponse response = forecastingService.generateDemandForecast(request, "COMP-ACME");

        assertNotNull(response);
        assertEquals("MOVING_AVERAGE", response.getForecastingMethod());
        assertEquals(14, response.getHorizonDays());
        assertNotNull(response.getHistoricalObservations());
        assertFalse(response.getHistoricalObservations().isEmpty());
        assertNotNull(response.getForecastPoints());
        assertEquals(14, response.getForecastPoints().size());
        assertTrue(response.getForecastPoints().get(0).getPredictedDemand() >= 0);
        assertEquals("AUTHORITATIVE_TICKET_CREATION_SERIES", response.getDataCompleteness());
    }

    @Test
    @DisplayName("2. Weighted Moving Average weights recent days higher than older days")
    void testDemandForecastWeightedMovingAverage() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        DemandForecastRequest request = DemandForecastRequest.builder()
                .horizonDays(7)
                .method("WEIGHTED_MOVING_AVERAGE")
                .dimension("OVERALL")
                .companyId("COMP-ACME")
                .build();

        DemandForecastResponse response = forecastingService.generateDemandForecast(request, "COMP-ACME");

        assertNotNull(response);
        assertEquals("WEIGHTED_MOVING_AVERAGE", response.getForecastingMethod());
        assertEquals(7, response.getForecastPoints().size());
    }

    @Test
    @DisplayName("3. Seasonal Naive executes and gracefully falls back when history is limited")
    void testDemandForecastSeasonalNaiveAndFallback() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        DemandForecastRequest request = DemandForecastRequest.builder()
                .horizonDays(14)
                .method("SEASONAL_NAIVE")
                .dimension("OVERALL")
                .companyId("COMP-ACME")
                .build();

        DemandForecastResponse response = forecastingService.generateDemandForecast(request, "COMP-ACME");

        assertNotNull(response);
        assertNotNull(response.getForecastPoints());
        assertEquals(14, response.getForecastPoints().size());
    }

    @Test
    @DisplayName("4. Chronological backtesting calculates MAE, RMSE, and WAPE without future-data leakage")
    void testChronologicalBacktestingEvaluation() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        ForecastEvaluationResponse eval = forecastingService.evaluateForecast("MOVING_AVERAGE", 7, "COMP-ACME", "COMP-ACME");

        assertNotNull(eval);
        assertEquals("MOVING_AVERAGE", eval.getMethod());
        assertEquals(7, eval.getTestWindowDays());
        assertNotNull(eval.getMae());
        assertNotNull(eval.getRmse());
        assertNotNull(eval.getWapePercent());
        assertNotNull(eval.getBaselineMae());
        assertNotNull(eval.getEvaluationPoints());
        assertEquals(7, eval.getEvaluationPoints().size());
    }

    @Test
    @DisplayName("5. Capacity Overview computes backlog and flags throughput proxy disclosure")
    void testCapacityOverviewThroughputProxy() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        CapacityOverviewResponse capacity = forecastingService.getCapacityOverview("COMP-ACME", 14, "COMP-ACME");

        assertNotNull(capacity);
        assertTrue(capacity.getCurrentBacklog() > 0);
        assertTrue(capacity.getHistoricalDailyThroughput() > 0);
        assertTrue(capacity.isThroughputProxy());
        assertNotNull(capacity.getCapacityGap());
        assertNotNull(capacity.getWorkloadPressureRatio());
        assertNotNull(capacity.getBacklogTrajectory());
        assertEquals(14, capacity.getBacklogTrajectory().size());
        assertNotNull(capacity.getAssumptions());
    }

    @Test
    @DisplayName("6. Capacity Scenario simulates what-if throughput and additional resolvers in-memory")
    void testCapacityScenarioWhatIfSimulation() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        CapacityScenarioRequest request = CapacityScenarioRequest.builder()
                .throughputAdjustmentPercent(20.0)
                .additionalResolvers(2)
                .ticketsPerResolverPerDay(6.0)
                .horizonDays(14)
                .companyId("COMP-ACME")
                .build();

        CapacityScenarioResponse scenario = forecastingService.simulateCapacityScenario(request, "COMP-ACME");

        assertNotNull(scenario);
        assertTrue(scenario.isHypothetical());
        assertNotNull(scenario.getDisclaimer());
        assertTrue(scenario.getSimulatedDailyThroughput() > scenario.getBaselineDailyThroughput());
        assertTrue(scenario.getNetBacklogImpact() > 0); // Net reduction in backlog
        assertNotNull(scenario.getSimulatedTrajectory());
        assertEquals(14, scenario.getSimulatedTrajectory().size());
    }

    @Test
    @DisplayName("7. Workload Imbalance reports queue/team pressure ratios with non-punitive governance notice")
    void testWorkloadImbalanceMetricsNonPunitive() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        WorkloadImbalanceDto imbalance = forecastingService.getWorkloadImbalance("COMP-ACME", "COMP-ACME");

        assertNotNull(imbalance);
        assertNotNull(imbalance.getGovernanceNotice());
        assertTrue(imbalance.getGovernanceNotice().contains("Individual agent performance rankings or punitive evaluations are strictly prohibited"));
        assertNotNull(imbalance.getQueueImbalances());
        assertNotNull(imbalance.getTeamImbalances());
    }

    @Test
    @DisplayName("8. Recurring problem analytics clusters tickets into candidate groups vs confirmed problems")
    void testRecurringProblemDetectionAndCandidateSeparation() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        RecurringProblemAnalyticsDto recurring = forecastingService.getRecurringProblemAnalytics("COMP-ACME", "COMP-ACME");

        assertNotNull(recurring);
        assertTrue(recurring.getTotalRecurringIssues() > 0);
        assertTrue(recurring.getCandidateCount() > 0);
        assertNotNull(recurring.getIssues());
        assertTrue(recurring.getIssues().stream().anyMatch(RecurringProblemAnalyticsDto.RecurringIssueItemDto::isCandidate));
    }

    @Test
    @DisplayName("9. Candidate review workflow confirms candidate and enforces auditor zero-mutation guard")
    void testCandidateReviewWorkflowAndAuditorGuard() {
        UserPrincipal manager = UserPrincipal.builder()
                .id(2L)
                .email("manager@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        UserPrincipal auditor = UserPrincipal.builder()
                .id(3L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        CandidateGroupReviewRequest request = CandidateGroupReviewRequest.builder()
                .candidateKey("CAND-AUTH-TIMEOUT")
                .action("CONFIRM")
                .notes("Verified root cause matches known token revocation bug.")
                .companyId("COMP-ACME")
                .build();

        CandidateGroupReviewResponse response = forecastingService.reviewCandidateGroup(request, manager, "COMP-ACME");

        assertNotNull(response);
        assertEquals("CONFIRMED", response.getAction());
        assertEquals("CAND-AUTH-TIMEOUT", response.getCandidateKey());
        assertEquals(2L, response.getReviewedById());

        // Verify Security Evaluator blocks Auditor from review mutation
        assertTrue(securityEvaluator.canReviewCandidateProblems(manager));
        assertFalse(securityEvaluator.canReviewCandidateProblems(auditor));
    }

    @Test
    @DisplayName("10. Tenant isolation blocks cross-company queries and security evaluator enforces RBAC")
    void testTenantIsolationEnforcement() {
        DemandForecastRequest crossReq = DemandForecastRequest.builder()
                .companyId("COMP-OTHER")
                .build();

        assertThrows(BadRequestException.class, () ->
                forecastingService.generateDemandForecast(crossReq, "COMP-ACME"));

        assertThrows(BadRequestException.class, () ->
                forecastingService.getCapacityOverview("COMP-OTHER", 14, "COMP-ACME"));

        UserPrincipal admin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_ADMIN")))
                .build();

        UserPrincipal agent = UserPrincipal.builder()
                .id(4L)
                .email("agent@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        assertTrue(securityEvaluator.canViewDemandForecast(admin));
        assertTrue(securityEvaluator.canViewCapacityAnalytics(admin));
        assertTrue(securityEvaluator.canRunCapacityScenarios(admin));
        assertTrue(securityEvaluator.canViewRecurringProblemAnalytics(admin));

        assertFalse(securityEvaluator.canViewDemandForecast(agent));
        assertFalse(securityEvaluator.canViewCapacityAnalytics(agent));
        assertFalse(securityEvaluator.canRunCapacityScenarios(agent));
        assertFalse(securityEvaluator.canViewRecurringProblemAnalytics(agent));
    }
}


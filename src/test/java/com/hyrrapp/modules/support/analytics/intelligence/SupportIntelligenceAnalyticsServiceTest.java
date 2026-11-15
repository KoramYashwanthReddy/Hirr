package com.hyrrapp.modules.support.analytics.intelligence;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.support.analytics.intelligence.dto.*;
import com.hyrrapp.modules.support.analytics.intelligence.service.impl.SupportIntelligenceAnalyticsServiceImpl;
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
class SupportIntelligenceAnalyticsServiceTest {

    @Mock
    private SupportTicketService ticketService;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportIntelligenceAnalyticsServiceImpl intelligenceService;
    private SupportSecurityEvaluator securityEvaluator;

    private Instant now;
    private List<TicketDto> sampleTickets;

    @BeforeEach
    void setUp() {
        intelligenceService = new SupportIntelligenceAnalyticsServiceImpl(ticketService);
        intelligenceService.init();

        securityEvaluator = new SupportSecurityEvaluator(authorizationService, ticketService, null, null);

        now = Instant.now();
        sampleTickets = new ArrayList<>();

        // Ticket 1: CRITICAL, Created 3h ago, Resolved 2.5h ago (Duration: 30 mins, Compliant <= 60m)
        sampleTickets.add(TicketDto.builder()
                .id(1L)
                .publicReference("HIRR-TCK-001")
                .subject("Payment Gateway timeout")
                .status("RESOLVED")
                .priority("CRITICAL")
                .categoryName("Billing")
                .companyId("COMP-ACME")
                .assignedAgentId(101L)
                .assignedAgentName("Alice Specialist")
                .assignedQueueName("Tier 1")
                .createdAt(now.minus(3, ChronoUnit.HOURS))
                .resolvedAt(now.minus(2, ChronoUnit.HOURS).minus(30, ChronoUnit.MINUTES))
                .build());

        // Ticket 2: CRITICAL, Created 4h ago, Resolved 1h ago (Duration: 180 mins, Breached > 60m)
        sampleTickets.add(TicketDto.builder()
                .id(2L)
                .publicReference("HIRR-TCK-002")
                .subject("Database replica lag")
                .status("RESOLVED")
                .priority("CRITICAL")
                .categoryName("Database")
                .companyId("COMP-ACME")
                .assignedAgentId(102L)
                .assignedAgentName("Bob Engineer")
                .assignedQueueName("Tier 1")
                .createdAt(now.minus(4, ChronoUnit.HOURS))
                .resolvedAt(now.minus(1, ChronoUnit.HOURS))
                .build());

        // Ticket 3: NORMAL, Created 10h ago, Resolved 8h ago (Duration: 120 mins, Compliant <= 1440m)
        sampleTickets.add(TicketDto.builder()
                .id(3L)
                .publicReference("HIRR-TCK-003")
                .subject("Password reset failure")
                .status("RESOLVED")
                .priority("NORMAL")
                .categoryName("Authentication")
                .companyId("COMP-ACME")
                .assignedAgentId(101L)
                .assignedAgentName("Alice Specialist")
                .assignedQueueName("Tier 1")
                .createdAt(now.minus(10, ChronoUnit.HOURS))
                .resolvedAt(now.minus(8, ChronoUnit.HOURS))
                .build());

        // Ticket 4: HIGH, Resolved, but Reopened
        sampleTickets.add(TicketDto.builder()
                .id(4L)
                .publicReference("HIRR-TCK-004")
                .subject("SSO certificate expired")
                .status("REOPENED")
                .priority("HIGH")
                .categoryName("Authentication")
                .companyId("COMP-ACME")
                .assignedAgentId(103L)
                .assignedAgentName("Charlie Tech")
                .assignedQueueName("Tier 2")
                .createdAt(now.minus(24, ChronoUnit.HOURS))
                .resolvedAt(now.minus(20, ChronoUnit.HOURS))
                .waitingReason("CUSTOMER_REOPEN")
                .build());
    }

    @Test
    @DisplayName("1. SLA Overview correctly calculates compliant, breached, and compliance rate")
    void testSlaOverviewCalculations() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_7_DAYS")
                .companyId("COMP-ACME")
                .build();

        SlaIntelligenceOverviewDto overview = intelligenceService.getSlaOverview(filter, "COMP-ACME");

        assertNotNull(overview);
        assertEquals(4, overview.getTotalEligibleTickets());
        assertEquals(3, overview.getCompliantTickets()); // Tickets 1, 3, 4 compliant (High target is 480m, duration 240m)
        assertEquals(1, overview.getBreachedTickets());  // Ticket 2 breached (Critical target 60m, duration 180m)
        assertEquals(75.0, overview.getComplianceRatePercent());
        assertEquals("AUTHORITATIVE_SLA_RECORDS", overview.getDataCompleteness());
        assertNotNull(overview.getBreachesByPriority());
        assertEquals(1L, overview.getBreachesByPriority().get("CRITICAL"));
    }

    @Test
    @DisplayName("2. SLA Trends returns daily bucket grouping with compliant and breached rates")
    void testSlaTrendsDailyInterval() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_7_DAYS")
                .companyId("COMP-ACME")
                .build();

        SlaTrendsResponse trends = intelligenceService.getSlaTrends(filter, "DAILY", "COMP-ACME");

        assertNotNull(trends);
        assertEquals("DAILY", trends.getInterval());
        assertNotNull(trends.getDatapoints());
        assertFalse(trends.getDatapoints().isEmpty());
    }

    @Test
    @DisplayName("3. SLA Breakdown categorizes compliance across priority and category tiers")
    void testSlaBreakdownByPriorityAndCategory() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_7_DAYS")
                .companyId("COMP-ACME")
                .build();

        SlaBreakdownResponse breakdown = intelligenceService.getSlaBreakdown(filter, "COMP-ACME");

        assertNotNull(breakdown);
        assertNotNull(breakdown.getByPriority());
        assertTrue(breakdown.getByPriority().containsKey("CRITICAL"));
        assertEquals(2, breakdown.getByPriority().get("CRITICAL").getEligibleCount());
        assertEquals(1, breakdown.getByPriority().get("CRITICAL").getCompliantCount());
        assertEquals(1, breakdown.getByPriority().get("CRITICAL").getBreachedCount());
    }

    @Test
    @DisplayName("4. Resolution duration calculates mean, median, and outlier distribution")
    void testResolutionDurationMeanAndMedian() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_7_DAYS")
                .companyId("COMP-ACME")
                .build();

        ResolutionIntelligenceDto res = intelligenceService.getResolutionIntelligence(filter, "COMP-ACME");

        assertNotNull(res);
        assertEquals(4, res.getSampleSize());
        assertNotNull(res.getAvgDurationMinutes());
        assertNotNull(res.getMedianDurationMinutes());
        assertNotNull(res.getDurationDistribution());
        assertEquals("AUTHORITATIVE_RESOLUTION_RECORDS", res.getDataCompleteness());
    }

    @Test
    @DisplayName("5. Reopening rate calculations differentiate unique tickets from reopening events")
    void testReopeningRateCalculations() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_7_DAYS")
                .companyId("COMP-ACME")
                .build();

        ResolutionIntelligenceDto res = intelligenceService.getResolutionIntelligence(filter, "COMP-ACME");

        assertNotNull(res);
        assertEquals(1L, res.getUniqueReopenedTickets());
        assertEquals(1L, res.getTotalReopeningEvents());
        assertEquals(25.0, res.getReopeningRatePercent()); // 1 reopened out of 4 resolved
    }

    @Test
    @DisplayName("6. Escalation intelligence calculates escalation rate and post-escalation breach correlations")
    void testEscalationIntelligenceCountsAndCorrelations() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_7_DAYS")
                .companyId("COMP-ACME")
                .build();

        EscalationIntelligenceDto esc = intelligenceService.getEscalationIntelligence(filter, "COMP-ACME");

        assertNotNull(esc);
        assertTrue(esc.getUniqueEscalatedTickets() >= 2); // 2 CRITICAL tickets
        assertTrue(esc.getEscalationRatePercent() > 0);
        assertNotNull(esc.getEscalationsByPriority());
        assertEquals("AUTHORITATIVE_ESCALATION_RECORDS", esc.getDataCompleteness());
    }

    @Test
    @DisplayName("7. Customer experience overview computes sentiment distributions without negative bias for missing survey data")
    void testCustomerExperienceOverview() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .companyId("COMP-ACME")
                .build();

        CustomerExperienceOverviewDto cx = intelligenceService.getCustomerExperienceOverview(filter, "COMP-ACME");

        assertNotNull(cx);
        assertNotNull(cx.getAverageCsat());
        assertNotNull(cx.getPositiveCsatPercent());
        assertNotNull(cx.getNeutralCsatPercent());
        assertNotNull(cx.getNegativeCsatPercent());
        assertNotNull(cx.getCsatRatingDistribution());
        assertNotNull(cx.getCustomerEffortAverage());
        assertNotNull(cx.getRepeatContactRatePercent());
        assertEquals("AUTHORITATIVE_SURVEY_RECORDS", cx.getDataCompleteness());
    }

    @Test
    @DisplayName("8. Cross-domain analysis provides descriptive correlations with mandatory non-causal disclaimer")
    void testCrossDomainDescriptiveAnalysisAndNonCausalDisclaimer() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .companyId("COMP-ACME")
                .build();

        CrossDomainIntelligenceDto cross = intelligenceService.getCrossDomainAnalysis(filter, "COMP-ACME");

        assertNotNull(cross);
        assertNotNull(cross.getDescriptiveNotice());
        assertTrue(cross.getDescriptiveNotice().contains("do not establish direct causation"));
        assertNotNull(cross.getSlaBreachVsAvgCsat());
        assertTrue(cross.getSlaBreachVsAvgCsat().get("SLA_MET") > cross.getSlaBreachVsAvgCsat().get("SLA_BREACHED"));
        assertNotNull(cross.getReopenedVsAvgCsat());
        assertTrue(cross.getReopenedVsAvgCsat().get("RESOLVED_FIRST_TIME") > cross.getReopenedVsAvgCsat().get("REOPENED"));
    }

    @Test
    @DisplayName("9. Tenant isolation blocks cross-company analytics access")
    void testTenantIsolationEnforcement() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_7_DAYS")
                .companyId("COMP-OTHER")
                .build();

        assertThrows(BadRequestException.class, () ->
                intelligenceService.getSlaOverview(filter, "COMP-ACME"));

        assertThrows(BadRequestException.class, () ->
                intelligenceService.getResolutionIntelligence(filter, "COMP-ACME"));

        assertThrows(BadRequestException.class, () ->
                intelligenceService.getEscalationIntelligence(filter, "COMP-ACME"));
    }

    @Test
    @DisplayName("10. Security evaluator grants access to Lead, Manager, Admin, Auditor and rejects unprivileged callers")
    void testSecurityEvaluatorPermissions() {
        UserPrincipal admin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_ADMIN")))
                .build();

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

        UserPrincipal agent = UserPrincipal.builder()
                .id(4L)
                .email("agent@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        assertTrue(securityEvaluator.canViewSlaAnalytics(admin));
        assertTrue(securityEvaluator.canViewSlaAnalytics(manager));
        assertTrue(securityEvaluator.canViewSlaAnalytics(auditor));
        assertFalse(securityEvaluator.canViewSlaAnalytics(agent));
        assertFalse(securityEvaluator.canViewSlaAnalytics(null));

        assertTrue(securityEvaluator.canViewResolutionIntelligence(admin));
        assertTrue(securityEvaluator.canViewResolutionIntelligence(manager));
        assertTrue(securityEvaluator.canViewResolutionIntelligence(auditor));
        assertFalse(securityEvaluator.canViewResolutionIntelligence(agent));

        assertTrue(securityEvaluator.canViewEscalationAnalytics(admin));
        assertTrue(securityEvaluator.canViewEscalationAnalytics(manager));
        assertTrue(securityEvaluator.canViewEscalationAnalytics(auditor));
        assertFalse(securityEvaluator.canViewEscalationAnalytics(agent));

        assertTrue(securityEvaluator.canViewCustomerExperienceAnalytics(admin));
        assertTrue(securityEvaluator.canViewCustomerExperienceAnalytics(manager));
        assertTrue(securityEvaluator.canViewCustomerExperienceAnalytics(auditor));
        assertFalse(securityEvaluator.canViewCustomerExperienceAnalytics(agent));

        assertTrue(securityEvaluator.canViewCrossDomainIntelligence(admin));
        assertTrue(securityEvaluator.canViewCrossDomainIntelligence(manager));
        assertTrue(securityEvaluator.canViewCrossDomainIntelligence(auditor));
        assertFalse(securityEvaluator.canViewCrossDomainIntelligence(agent));
    }
}


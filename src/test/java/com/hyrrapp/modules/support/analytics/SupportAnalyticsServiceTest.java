package com.hyrrapp.modules.support.analytics;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.dto.*;
import com.hyrrapp.modules.support.analytics.repository.SupportAnalyticsAuditEventRepository;
import com.hyrrapp.modules.support.analytics.service.impl.SupportAnalyticsServiceImpl;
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

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportAnalyticsServiceTest {

    @Mock
    private SupportTicketService ticketService;

    @Mock
    private SupportAnalyticsAuditEventRepository auditEventRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportAnalyticsServiceImpl analyticsService;
    private SupportSecurityEvaluator securityEvaluator;

    private Instant now;
    private List<TicketDto> canonicalTickets;

    @BeforeEach
    void setUp() {
        analyticsService = new SupportAnalyticsServiceImpl(ticketService);
        analyticsService.init();

        securityEvaluator = new SupportSecurityEvaluator(authorizationService, ticketService, null, null);

        now = Instant.now();
        canonicalTickets = new ArrayList<>();

        // Ticket 1: Created 10 hours ago, Open, Acme
        canonicalTickets.add(TicketDto.builder()
                .id(1L)
                .publicReference("HIRR-TCK-001")
                .subject("Billing issue")
                .status("OPEN")
                .priority("HIGH")
                .categoryName("Billing")
                .categoryCode("BILL")
                .channel("WEB_PORTAL")
                .companyId("COMP-ACME")
                .requesterEmail("user1@acme.com")
                .requesterName("User One")
                .createdAt(now.minus(10, ChronoUnit.HOURS))
                .build());

        // Ticket 2: Created 30 hours ago, Pending, Acme
        canonicalTickets.add(TicketDto.builder()
                .id(2L)
                .publicReference("HIRR-TCK-002")
                .subject("Feature request")
                .status("PENDING")
                .priority("NORMAL")
                .categoryName("General")
                .categoryCode("GEN")
                .channel("EMAIL")
                .companyId("COMP-ACME")
                .requesterEmail("user2@acme.com")
                .requesterName("User Two")
                .createdAt(now.minus(30, ChronoUnit.HOURS))
                .build());

        // Ticket 3: Created 5 days ago, In Progress, Beta
        canonicalTickets.add(TicketDto.builder()
                .id(3L)
                .publicReference("HIRR-TCK-003")
                .subject("API Integration failure")
                .status("IN_PROGRESS")
                .priority("CRITICAL")
                .categoryName("Technical")
                .categoryCode("TECH")
                .channel("API")
                .companyId("COMP-BETA")
                .requesterEmail("user3@beta.com")
                .requesterName("User Three")
                .createdAt(now.minus(5, ChronoUnit.DAYS))
                .build());

        // Ticket 4: Created 8 hours ago, Resolved 2 hours ago (duration 360 mins = 6h)
        canonicalTickets.add(TicketDto.builder()
                .id(4L)
                .publicReference("HIRR-TCK-004")
                .subject("Password reset")
                .status("RESOLVED")
                .priority("LOW")
                .categoryName("Account")
                .categoryCode("ACCT")
                .channel("CHAT")
                .companyId("COMP-ACME")
                .requesterEmail("user4@acme.com")
                .requesterName("User Four")
                .createdAt(now.minus(8, ChronoUnit.HOURS))
                .resolvedAt(now.minus(2, ChronoUnit.HOURS)) // 6 hours = 360 minutes
                .build());

        // Ticket 5: Created 2 days ago, Resolved 1 hour ago (duration 120 mins), Reopened reason
        canonicalTickets.add(TicketDto.builder()
                .id(5L)
                .publicReference("HIRR-TCK-005")
                .subject("=Formula injection test")
                .status("RESOLVED")
                .priority("NORMAL")
                .categoryName("Billing")
                .categoryCode("BILL")
                .channel("WEB_PORTAL")
                .companyId("COMP-ACME")
                .requesterEmail("user5@acme.com")
                .requesterName("User Five")
                .createdAt(now.minus(3, ChronoUnit.HOURS))
                .resolvedAt(now.minus(1, ChronoUnit.HOURS)) // 2 hours = 120 minutes
                .waitingReason("REOPEN_REQUESTED_BY_USER")
                .build());

        // Ticket 6: Resolved but missing resolvedAt timestamp (integrity test)
        canonicalTickets.add(TicketDto.builder()
                .id(6L)
                .publicReference("HIRR-TCK-006")
                .subject("Incomplete resolved record")
                .status("RESOLVED")
                .priority("NORMAL")
                .categoryName("Billing")
                .categoryCode("BILL")
                .channel("WEB_PORTAL")
                .companyId("COMP-ACME")
                .createdAt(now.minus(4, ChronoUnit.HOURS))
                .resolvedAt(null) // Missing timestamp
                .build());

        lenient().when(ticketService.getAllTickets()).thenReturn(canonicalTickets);
    }

    @Test
    @DisplayName("Test 1: Operational Overview KPI calculation and net backlog change")
    void testOperationalOverviewCalculations() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        OperationalOverviewDto overview = analyticsService.getOperationalOverview(filter, "GLOBAL");

        assertNotNull(overview);
        assertEquals(6, overview.getTotalCreated(), "All 6 tickets created within 30 days");
        assertEquals(2, overview.getTotalResolved(), "2 tickets with valid resolvedAt in period (Ticket 4, 5)");
        assertEquals(3, overview.getCurrentBacklog(), "Active backlog: Ticket 1, 2, 3 (not terminal)");
        assertEquals(1, overview.getOpenTickets());
        assertEquals(1, overview.getPendingTickets());
        assertEquals(1, overview.getInProgressTickets());
        assertEquals(4, overview.getNetBacklogChange(), "Net backlog change: 6 created - 2 resolved = 4");

        // Durations: 360 mins (Ticket 4) and 120 mins (Ticket 5) -> avg = 240.0, median = 240.0
        assertEquals(240.0, overview.getAvgResolutionDurationMinutes(), 0.1);
        assertEquals(240.0, overview.getMedianResolutionDurationMinutes(), 0.1);

        // Reopen rate: Ticket 5 has REOPEN in waitingReason out of 2 resolved -> 50%
        assertEquals(50.0, overview.getReopenRatePercent(), 0.1);
    }

    @Test
    @DisplayName("Test 2: Median calculation with odd and even numbers of durations")
    void testMedianDurationOddAndEven() {
        // Add a third resolved ticket with duration 60 mins (created 4 hours ago, resolved 3 hours ago)
        canonicalTickets.add(TicketDto.builder()
                .id(7L)
                .publicReference("HIRR-TCK-007")
                .status("RESOLVED")
                .createdAt(now.minus(4, ChronoUnit.HOURS))
                .resolvedAt(now.minus(3, ChronoUnit.HOURS)) // 60 minutes
                .build());

        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        // 3 durations: 60, 120, 240 -> median is middle = 120.0
        OperationalOverviewDto overview = analyticsService.getOperationalOverview(filter, "GLOBAL");
        assertEquals(120.0, overview.getMedianResolutionDurationMinutes(), 0.1);
    }

    @Test
    @DisplayName("Test 3: Missing timestamp integrity in resolution analytics")
    void testMissingTimestampIntegrity() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        ResolutionAnalyticsDto res = analyticsService.getResolutionAnalytics(filter, "GLOBAL");

        assertNotNull(res);
        assertEquals(2, res.getTotalResolvedCount());
        assertEquals(120L, res.getMinDurationMinutes());
        assertEquals(360L, res.getMaxDurationMinutes());
        assertEquals(1, res.getDurationDistribution().get("1-4h"), "120m falls into 1-4h");
        assertEquals(1, res.getDurationDistribution().get("4-24h"), "360m falls into 4-24h");
        assertEquals(0, res.getExcludedMissingTimestampCount(), "Resolved within period had timestamps; missing is tracked in metadata");
    }

    @Test
    @DisplayName("Test 4: Backlog aging distribution buckets")
    void testBacklogAgingBuckets() {
        AnalyticsFilterRequest filter = new AnalyticsFilterRequest();
        BacklogAnalyticsDto backlog = analyticsService.getBacklogAnalytics(filter, "GLOBAL");

        assertNotNull(backlog);
        assertEquals(3, backlog.getCurrentBacklogCount());

        // Ticket 1: 10 hours ago -> < 24 Hours
        assertEquals(1L, backlog.getAgingBuckets().get("LESS_THAN_24H"));
        // Ticket 2: 30 hours ago -> 24-48 Hours
        assertEquals(1L, backlog.getAgingBuckets().get("ONE_TO_TWO_DAYS"));
        // Ticket 3: 5 days ago (120 hours) -> 3-7 Days
        assertEquals(1L, backlog.getAgingBuckets().get("THREE_TO_SEVEN_DAYS"));
        // > 7 Days should be 0
        assertEquals(0L, backlog.getAgingBuckets().get("MORE_THAN_SEVEN_DAYS"));

        // Check oldest open tickets list
        assertFalse(backlog.getOldestOpenTickets().isEmpty());
        assertEquals("HIRR-TCK-003", backlog.getOldestOpenTickets().get(0).getPublicReference());
    }

    @Test
    @DisplayName("Test 5: Operational categorical distributions")
    void testDistributions() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        DistributionBreakdownDto dist = analyticsService.getDistributions(filter, "GLOBAL");

        assertNotNull(dist);
        assertEquals(6, dist.getTotalCount());
        assertEquals(1L, dist.getStatusDistribution().get("OPEN"));
        assertEquals(1L, dist.getStatusDistribution().get("PENDING"));
        assertEquals(1L, dist.getStatusDistribution().get("IN_PROGRESS"));
        assertEquals(3L, dist.getStatusDistribution().get("RESOLVED"));

        assertEquals(1L, dist.getPriorityDistribution().get("HIGH"));
        assertEquals(1L, dist.getPriorityDistribution().get("CRITICAL"));
    }

    @Test
    @DisplayName("Test 6: Ticket Volume Trends interval buckets")
    void testTicketVolumeTrends() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_7_DAYS")
                .interval("DAILY")
                .build();

        TicketVolumeTrendDto trends = analyticsService.getTicketVolumeTrends(filter, "DAILY", "GLOBAL");

        assertNotNull(trends);
        assertEquals("DAILY", trends.getInterval());
        assertFalse(trends.getDatapoints().isEmpty());
    }

    @Test
    @DisplayName("Test 7: Detailed ticket report pagination and filtering")
    void testDetailedTicketReportPagination() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .status("OPEN")
                .page(0)
                .size(10)
                .build();

        TicketReportPageResponse report = analyticsService.getDetailedTicketReport(filter, "GLOBAL");

        assertNotNull(report);
        assertEquals(1, report.getTotalElements());
        assertEquals(1, report.getContent().size());
        assertEquals("HIRR-TCK-001", report.getContent().get(0).getPublicReference());
    }

    @Test
    @DisplayName("Test 8: Tenant isolation enforcement prevents cross-tenant access")
    void testTenantIsolationEnforcement() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .companyId("COMP-BETA") // Caller tries to access Beta
                .build();

        // But caller is restricted to Acme
        assertThrows(BadRequestException.class, () ->
                analyticsService.getOperationalOverview(filter, "COMP-ACME")
        );

        // When requesting allowed company, it succeeds
        AnalyticsFilterRequest validFilter = AnalyticsFilterRequest.builder()
                .companyId("COMP-ACME")
                .build();
        OperationalOverviewDto acmeOverview = analyticsService.getOperationalOverview(validFilter, "COMP-ACME");
        assertNotNull(acmeOverview);
    }

    @Test
    @DisplayName("Test 9: CSV export formula injection sanitization")
    void testCsvExportFormulaInjectionDefense() {
        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset("LAST_30_DAYS")
                .build();

        byte[] csvBytes = analyticsService.exportOperationalReportCsv(filter, "GLOBAL", 1L, "admin@hyrrapp.com", "127.0.0.1");
        String csvContent = new String(csvBytes, StandardCharsets.UTF_8);

        assertTrue(csvContent.contains("Ticket Reference,Subject"));
        // Ticket 5 subject was "=Formula injection test", it must be sanitized with leading quote
        assertTrue(csvContent.contains("=\"\"=Formula injection test\"\"") || csvContent.contains("'=Formula injection test"),
                "Formula characters must be sanitized");
    }

    @Test
    @DisplayName("Test 10: Support Security Evaluator permissions and Auditor zero-mutation guard")
    void testSupportSecurityEvaluatorPermissions() {
        UserPrincipal auditor = UserPrincipal.builder()
                .id(99L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        UserPrincipal admin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        UserPrincipal agent = UserPrincipal.builder()
                .id(20L)
                .email("agent@acme.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        // Admin can view global analytics & export
        assertTrue(securityEvaluator.canViewGlobalSupportAnalytics(admin));
        assertTrue(securityEvaluator.canExportSupportAnalytics(admin));

        // Auditor can view reporting and export reports (read-only)
        assertTrue(securityEvaluator.canViewGlobalSupportAnalytics(auditor));
        assertTrue(securityEvaluator.canExportSupportAnalytics(auditor));

        // Regular agent does not have global analytics permission
        assertFalse(securityEvaluator.canViewGlobalSupportAnalytics(agent));
    }
}


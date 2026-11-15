package com.hyrrapp.modules.support.analytics.executive;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.executive.dto.*;
import com.hyrrapp.modules.support.analytics.executive.entity.SupportExecutiveExportAuditLogEntity;
import com.hyrrapp.modules.support.analytics.executive.entity.SupportExecutiveExportRequestEntity;
import com.hyrrapp.modules.support.analytics.executive.repository.SupportExecutiveExportAuditLogRepository;
import com.hyrrapp.modules.support.analytics.executive.repository.SupportExecutiveExportRequestRepository;
import com.hyrrapp.modules.support.analytics.executive.service.impl.SupportExecutiveDashboardExportServiceImpl;
import com.hyrrapp.modules.support.analytics.executive.util.ExecutiveExportCsvUtil;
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

import java.io.File;
import java.nio.file.Files;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportExecutiveDashboardExportServiceTest {

    @Mock
    private SupportTicketService ticketService;

    @Mock
    private SupportExecutiveExportRequestRepository exportRequestRepository;

    @Mock
    private SupportExecutiveExportAuditLogRepository exportAuditLogRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportExecutiveDashboardExportServiceImpl exportService;
    private SupportSecurityEvaluator securityEvaluator;

    private Instant now;
    private List<TicketDto> sampleTickets;
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal acmeUserPrincipal;

    @BeforeEach
    void setUp() {
        exportService = new SupportExecutiveDashboardExportServiceImpl(
                ticketService, exportRequestRepository, exportAuditLogRepository);
        exportService.init();

        securityEvaluator = new SupportSecurityEvaluator(authorizationService, ticketService, null, null);

        now = Instant.now();
        sampleTickets = new ArrayList<>();

        for (int i = 1; i <= 20; i++) {
            Instant created = now.minus(i % 14, ChronoUnit.DAYS).minus(i * 2, ChronoUnit.HOURS);
            Instant resolved = (i % 2 == 0) ? created.plus(3, ChronoUnit.HOURS) : null;
            String status = (resolved != null) ? "RESOLVED" : "OPEN";

            sampleTickets.add(TicketDto.builder()
                    .id((long) i)
                    .publicReference("TCK-" + (1000 + i))
                    .subject(i % 3 == 0 ? "=cmd|' /C calc'!A0" : "Normal customer inquiry " + i)
                    .status(status)
                    .priority(i % 4 == 0 ? "CRITICAL" : (i % 3 == 0 ? "HIGH" : "NORMAL"))
                    .categoryName(i % 3 == 0 ? "Security" : "Billing")
                    .companyId(i % 2 == 0 ? "COMP-ACME" : "COMP-BETA")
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

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        acmeUserPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("user@acme.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();
    }

    @Test
    @DisplayName("1. Executive Overview KPI Calculations & Composite Health Index")
    void testExecutiveOverviewKpis() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        ExecutiveDashboardOverviewDto overview = exportService.getExecutiveOverview(
                "LAST_30_DAYS", null, null, "GLOBAL", "GLOBAL");

        assertNotNull(overview);
        assertEquals(20, overview.getTotalCasesCreated());
        assertEquals(10, overview.getOpenCases());
        assertEquals(10, overview.getResolvedCases());
        assertTrue(overview.getSlaComplianceRatePercent() >= 0.0 && overview.getSlaComplianceRatePercent() <= 100.0);
        assertTrue(overview.getHealthScore() >= 0.0 && overview.getHealthScore() <= 100.0);
        assertNotNull(overview.getBacklogStatus());
        assertEquals("GLOBAL", overview.getCompanyScope());
    }

    @Test
    @DisplayName("2. Company Health Scorecards & Status Classification")
    void testCompanyHealthScorecards() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        List<CompanySupportHealthDto> cards = exportService.getCompanyHealthCards("GLOBAL");

        assertNotNull(cards);
        assertFalse(cards.isEmpty());
        assertTrue(cards.stream().anyMatch(c -> "COMP-ACME".equals(c.getCompanyId())));
        assertTrue(cards.stream().anyMatch(c -> "COMP-BETA".equals(c.getCompanyId())));

        for (CompanySupportHealthDto card : cards) {
            assertTrue(card.getSlaComplianceRate() >= 0.0 && card.getSlaComplianceRate() <= 100.0);
            assertNotNull(card.getHealthStatus());
            assertEquals(10, card.getTotalTickets());
        }
    }

    @Test
    @DisplayName("3. Company Reports Pagination and Headers")
    void testCompanySupportReportsPagination() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);

        CompanySupportReportRequest request = CompanySupportReportRequest.builder()
                .reportType("OPERATIONAL_PERFORMANCE")
                .companyId("COMP-ACME")
                .page(0)
                .size(5)
                .build();

        CompanySupportReportResponse report = exportService.getCompanyReport(request, "GLOBAL");

        assertNotNull(report);
        assertEquals("OPERATIONAL_PERFORMANCE", report.getReportType());
        assertEquals(5, report.getRows().size());
        assertEquals(10, report.getTotalRecords()); // 10 tickets for COMP-ACME
        assertEquals(2, report.getTotalPages());
        assertNotNull(report.getHeaders());
        assertFalse(report.getHeaders().isEmpty());
    }

    @Test
    @DisplayName("4. OWASP Formula Injection Neutralization in CSV Utility")
    void testFormulaInjectionNeutralization() {
        // Test dangerous prefixes: =, +, -, @, \t, \r
        assertEquals("'=1+1", ExecutiveExportCsvUtil.sanitizeCell("=1+1"));
        assertEquals("'+cmd|' /C calc'!A0", ExecutiveExportCsvUtil.sanitizeCell("+cmd|' /C calc'!A0"));
        assertEquals("'-2+3", ExecutiveExportCsvUtil.sanitizeCell("-2+3"));
        assertEquals("'@SUM(A1:A10)", ExecutiveExportCsvUtil.sanitizeCell("@SUM(A1:A10)"));
        assertEquals("'\tTabDelimited", ExecutiveExportCsvUtil.sanitizeCell("\tTabDelimited"));
        assertEquals("Safe Text", ExecutiveExportCsvUtil.sanitizeCell("Safe Text"));
        assertEquals("", ExecutiveExportCsvUtil.sanitizeCell(""));
        assertEquals("", ExecutiveExportCsvUtil.sanitizeCell(null));
    }

    @Test
    @DisplayName("5. RFC 4180 CSV Formatting and Quote Escaping")
    void testRfc4180CsvFormatting() {
        List<String> row = List.of("Normal", "Contains,Comma", "Contains \"Quotes\"", "=Formula");
        String formatted = ExecutiveExportCsvUtil.formatRow(row);

        assertTrue(formatted.endsWith("\r\n"));
        assertTrue(formatted.contains("\"Contains,Comma\""));
        assertTrue(formatted.contains("\"Contains \"\"Quotes\"\"\""));
        assertTrue(formatted.contains("'=Formula"));
    }

    @Test
    @DisplayName("6. SHA-256 Checksum Computation")
    void testSha256ChecksumCalculation() {
        byte[] testBytes = "HirrApp Enterprise Export Sample".getBytes();
        String hash1 = ExecutiveExportCsvUtil.calculateSha256(testBytes);
        String hash2 = ExecutiveExportCsvUtil.calculateSha256(testBytes);

        assertNotNull(hash1);
        assertEquals(64, hash1.length());
        assertEquals(hash1, hash2); // Deterministic
    }

    @Test
    @DisplayName("7. Export Request Creation, Persistence and Download")
    void testCreateAndDownloadExport() {
        when(ticketService.getAllTickets()).thenReturn(sampleTickets);
        org.mockito.ArgumentCaptor<SupportExecutiveExportRequestEntity> captor =
                org.mockito.ArgumentCaptor.forClass(SupportExecutiveExportRequestEntity.class);
        when(exportRequestRepository.save(captor.capture())).thenAnswer(invocation -> invocation.getArgument(0));

        CreateExportRequest req = CreateExportRequest.builder()
                .reportType("EXECUTIVE_SUMMARY")
                .format("CSV")
                .companyId("GLOBAL")
                .build();

        ExportRequestSummaryDto summary = exportService.createExportRequest(req, adminPrincipal, "GLOBAL");

        assertNotNull(summary);
        assertNotNull(summary.getExportId());
        assertEquals("COMPLETED", summary.getStatus());
        assertTrue(summary.getFileSizeBytes() > 0);
        assertNotNull(summary.getSha256Hash());

        SupportExecutiveExportRequestEntity savedEntity = captor.getValue();
        assertNotNull(savedEntity);
        assertNotNull(savedEntity.getStoragePath());
        assertTrue(new File(savedEntity.getStoragePath()).exists());

        when(exportRequestRepository.findByExportId(summary.getExportId())).thenReturn(Optional.of(savedEntity));

        ExportDownloadDto download = exportService.downloadExport(summary.getExportId(), adminPrincipal, "GLOBAL");

        assertNotNull(download);
        assertEquals(summary.getExportId(), download.getExportId());
        assertNotNull(download.getContentBytes());
        assertTrue(download.getContentBytes().length > 0);
        assertEquals(summary.getSha256Hash(), download.getSha256Hash());
    }

    @Test
    @DisplayName("8. Export Expiration Enforcement Throws BadRequestException")
    void testExportExpirationEnforcement() {
        String exportId = "EXP-EXPIRED-001";
        SupportExecutiveExportRequestEntity expiredEntity = SupportExecutiveExportRequestEntity.builder()
                .exportId(exportId)
                .reportType("EXECUTIVE_SUMMARY")
                .companyScope("GLOBAL")
                .format("CSV")
                .status("COMPLETED")
                .expiresAt(Instant.now().minus(1, ChronoUnit.DAYS)) // Expired
                .createdAt(Instant.now().minus(8, ChronoUnit.DAYS))
                .build();

        when(exportRequestRepository.findByExportId(exportId)).thenReturn(Optional.of(expiredEntity));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                exportService.downloadExport(exportId, adminPrincipal, "GLOBAL"));

        assertTrue(ex.getMessage().contains("expired"));
    }

    @Test
    @DisplayName("9. Tenant Isolation Enforces Rejection of Cross-Company Access")
    void testTenantIsolationRejection() {
        String exportId = "EXP-TENANT-001";
        SupportExecutiveExportRequestEntity entity = SupportExecutiveExportRequestEntity.builder()
                .exportId(exportId)
                .reportType("EXECUTIVE_SUMMARY")
                .companyScope("COMP-BETA") // Belongs to BETA
                .format("CSV")
                .status("COMPLETED")
                .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .createdAt(Instant.now())
                .build();

        when(exportRequestRepository.findByExportId(exportId)).thenReturn(Optional.of(entity));

        // Acme user trying to download BETA export
        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                exportService.downloadExport(exportId, acmeUserPrincipal, "COMP-ACME"));

        assertTrue(ex.getMessage().contains("Cross-tenant export access denied"));
    }

    @Test
    @DisplayName("10. Security Evaluator RBAC & Auditor Zero-Mutation Guard")
    void testSecurityEvaluatorPermissionsAndAuditorGuard() {
        // Super Admin & Support Admin permissions
        assertTrue(securityEvaluator.canViewExecutiveDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canViewCompanySupportReports(adminPrincipal));
        assertTrue(securityEvaluator.canCreateSupportExports(adminPrincipal));
        assertTrue(securityEvaluator.canDownloadSupportExports(adminPrincipal));
        assertTrue(securityEvaluator.canViewExportAuditLogs(adminPrincipal));

        // Auditor Permissions: Full Visibility, ZERO Mutation
        assertTrue(securityEvaluator.canViewExecutiveDashboard(auditorPrincipal));
        assertTrue(securityEvaluator.canViewCompanySupportReports(auditorPrincipal));
        assertTrue(securityEvaluator.canDownloadSupportExports(auditorPrincipal));
        assertTrue(securityEvaluator.canViewExportAuditLogs(auditorPrincipal));

        // Auditor Zero-Mutation Guard: canCreateSupportExports MUST be FALSE
        assertFalse(securityEvaluator.canCreateSupportExports(auditorPrincipal));
    }
}


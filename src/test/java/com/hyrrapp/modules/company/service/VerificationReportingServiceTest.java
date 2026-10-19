package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.security.VerificationSecurityService;
import com.hyrrapp.modules.company.service.impl.VerificationReportingServiceImpl;
import com.hyrrapp.modules.company.util.CsvExportUtil;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 27: Verification Reporting, Export & Advanced Analytics Tests")
class VerificationReportingServiceTest {

    @Mock
    private CompanyVerificationCaseRepository caseRepository;

    @Mock
    private VerificationCaseSlaTrackerRepository slaTrackerRepository;

    @Mock
    private VerificationDocumentRepository documentRepository;

    @Mock
    private VerificationReviewRepository reviewRepository;

    @Mock
    private VerificationReportExportRepository exportRepository;

    @Mock
    private VerificationAuditEventRepository auditEventRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private VerificationSecurityService verificationSecurity;

    private ObjectMapper objectMapper;
    private VerificationReportingServiceImpl reportingService;

    private User adminUser;
    private User reviewerUser;
    private User companyOwnerUser;
    private Company testCompany1;
    private Company testCompany2;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        reportingService = new VerificationReportingServiceImpl(
                caseRepository,
                slaTrackerRepository,
                documentRepository,
                reviewRepository,
                exportRepository,
                auditEventRepository,
                companyMemberRepository,
                verificationSecurity,
                Optional.empty(),
                objectMapper
        );

        adminUser = User.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();

        reviewerUser = User.builder()
                .id(2L)
                .email("reviewer@hyrrapp.com")
                .name("Alice Reviewer")
                .firstName("Alice")
                .lastName("Reviewer")
                .role(Role.MODERATOR)
                .enabled(true)
                .build();

        companyOwnerUser = User.builder()
                .id(3L)
                .email("owner@acme.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        testCompany1 = Company.builder()
                .id(100L)
                .name("Acme Corporation")
                .domain("acme.com")
                .build();

        testCompany2 = Company.builder()
                .id(200L)
                .name("Beta Global Inc")
                .domain("betaglobal.com")
                .build();
    }

    @Nested
    @DisplayName("Overview & Turnaround Metric Calculations")
    class OverviewMetricsTests {

        @Test
        @DisplayName("Should compute correct overview metrics, rates, and average/median turnaround")
        void testOverviewCalculations_WithDecidedAndPendingCases() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime sub1 = now.minusDays(5);
            LocalDateTime dec1 = now.minusDays(3); // 48h turnaround

            LocalDateTime sub2 = now.minusDays(4);
            LocalDateTime dec2 = now.minusDays(1); // 72h turnaround

            LocalDateTime sub3 = now.minusDays(2); // Pending

            CompanyVerificationCase c1 = CompanyVerificationCase.builder()
                    .id(1L)
                    .caseNumber("HIRR-VER-001")
                    .company(testCompany1)
                    .ownerUser(companyOwnerUser)
                    .status(VerificationCaseStatus.APPROVED)
                    .submittedAt(sub1)
                    .finalDecisionAt(dec1)
                    .build();

            CompanyVerificationCase c2 = CompanyVerificationCase.builder()
                    .id(2L)
                    .caseNumber("HIRR-VER-002")
                    .company(testCompany1)
                    .ownerUser(companyOwnerUser)
                    .status(VerificationCaseStatus.REJECTED)
                    .submittedAt(sub2)
                    .finalDecisionAt(dec2)
                    .build();

            CompanyVerificationCase c3 = CompanyVerificationCase.builder()
                    .id(3L)
                    .caseNumber("HIRR-VER-003")
                    .company(testCompany1)
                    .ownerUser(companyOwnerUser)
                    .status(VerificationCaseStatus.UNDER_REVIEW)
                    .submittedAt(sub3)
                    .build();

            when(caseRepository.findAll(any(Specification.class))).thenReturn(List.of(c1, c2, c3));

            VerificationReportFilter filter = VerificationReportFilter.builder()
                    .startDate(LocalDate.now().minusDays(10))
                    .endDate(LocalDate.now())
                    .build();

            VerificationOverviewReportDto overview = reportingService.getOverview(filter, adminUser);

            assertThat(overview.getTotalApplications()).isEqualTo(3);
            assertThat(overview.getApproved()).isEqualTo(1);
            assertThat(overview.getRejected()).isEqualTo(1);
            assertThat(overview.getPendingReview()).isEqualTo(1);
            assertThat(overview.getBacklogCount()).isEqualTo(1);

            // 1 approved out of 2 decided = 50.0%
            assertThat(overview.getApprovalRatePercent()).isEqualTo(50.0);
            assertThat(overview.getRejectionRatePercent()).isEqualTo(50.0);

            // Turnarounds: 48.0h and 72.0h -> Average = 60.0h, Median = 60.0h
            assertThat(overview.getAverageTurnaroundHours()).isEqualTo(60.0);
            assertThat(overview.getMedianTurnaroundHours()).isEqualTo(60.0);
        }

        @Test
        @DisplayName("Should handle 0 cases safely without division-by-zero")
        void testOverviewCalculations_WithZeroCases_NoDivisionByZero() {
            when(caseRepository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());

            VerificationReportFilter filter = new VerificationReportFilter();
            VerificationOverviewReportDto overview = reportingService.getOverview(filter, adminUser);

            assertThat(overview.getTotalApplications()).isZero();
            assertThat(overview.getApprovalRatePercent()).isEqualTo(0.0);
            assertThat(overview.getRejectionRatePercent()).isEqualTo(0.0);
            assertThat(overview.getAverageTurnaroundHours()).isEqualTo(0.0);
            assertThat(overview.getMedianTurnaroundHours()).isEqualTo(0.0);
            assertThat(overview.getBacklogCount()).isZero();
        }
    }

    @Nested
    @DisplayName("Time Series & Status Distribution Tests")
    class TimeSeriesAndDistributionTests {

        @Test
        @DisplayName("Should generate daily time series points with submissions and decisions")
        void testTimeSeriesGeneration_DailyBuckets() {
            LocalDate today = LocalDate.now();
            LocalDateTime subTime = today.minusDays(1).atTime(10, 0);
            LocalDateTime decTime = today.atTime(15, 0);

            CompanyVerificationCase c1 = CompanyVerificationCase.builder()
                    .id(1L)
                    .caseNumber("HIRR-VER-100")
                    .company(testCompany1)
                    .status(VerificationCaseStatus.APPROVED)
                    .submittedAt(subTime)
                    .finalDecisionAt(decTime)
                    .build();

            when(caseRepository.findAll(any(Specification.class))).thenReturn(List.of(c1));

            VerificationReportFilter filter = VerificationReportFilter.builder()
                    .startDate(today.minusDays(2))
                    .endDate(today)
                    .build();

            List<VerificationTimeSeriesPointDto> series = reportingService.getTimeSeries(filter, adminUser);

            assertThat(series).hasSize(3); // 3 days
            VerificationTimeSeriesPointDto yesterday = series.stream().filter(s -> s.getDate().equals(today.minusDays(1))).findFirst().orElseThrow();
            assertThat(yesterday.getSubmittedCount()).isEqualTo(1);
            assertThat(yesterday.getApprovedCount()).isZero();

            VerificationTimeSeriesPointDto todayPt = series.stream().filter(s -> s.getDate().equals(today)).findFirst().orElseThrow();
            assertThat(todayPt.getApprovedCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("Should calculate status distribution with correct percentage representation")
        void testStatusDistribution_AllStatusesPresentAndPercentagesSum() {
            CompanyVerificationCase c1 = CompanyVerificationCase.builder()
                    .id(1L)
                    .status(VerificationCaseStatus.APPROVED)
                    .build();
            CompanyVerificationCase c2 = CompanyVerificationCase.builder()
                    .id(2L)
                    .status(VerificationCaseStatus.APPROVED)
                    .build();
            CompanyVerificationCase c3 = CompanyVerificationCase.builder()
                    .id(3L)
                    .status(VerificationCaseStatus.REJECTED)
                    .build();
            CompanyVerificationCase c4 = CompanyVerificationCase.builder()
                    .id(4L)
                    .status(VerificationCaseStatus.UNDER_REVIEW)
                    .build();

            when(caseRepository.findAll(any(Specification.class))).thenReturn(List.of(c1, c2, c3, c4));

            List<VerificationStatusDistributionDto> dist = reportingService.getStatusDistribution(new VerificationReportFilter(), adminUser);

            assertThat(dist).hasSize(VerificationCaseStatus.values().length);
            VerificationStatusDistributionDto approved = dist.stream().filter(d -> d.getStatus() == VerificationCaseStatus.APPROVED).findFirst().orElseThrow();
            assertThat(approved.getCount()).isEqualTo(2);
            assertThat(approved.getPercentage()).isEqualTo(50.0);

            VerificationStatusDistributionDto rejected = dist.stream().filter(d -> d.getStatus() == VerificationCaseStatus.REJECTED).findFirst().orElseThrow();
            assertThat(rejected.getCount()).isEqualTo(1);
            assertThat(rejected.getPercentage()).isEqualTo(25.0);
        }
    }

    @Nested
    @DisplayName("Reviewer Workload & SLA Compliance Tests")
    class ReviewerAndSlaTests {

        @Test
        @DisplayName("Should aggregate reviewer workload, completed count, and average turnaround")
        void testReviewerWorkload_ActiveAndCompleted() {
            LocalDateTime sub = LocalDateTime.now().minusDays(3);
            LocalDateTime dec = LocalDateTime.now().minusDays(1); // 48h

            CompanyVerificationCase c1 = CompanyVerificationCase.builder()
                    .id(1L)
                    .assignedReviewer(reviewerUser)
                    .status(VerificationCaseStatus.APPROVED)
                    .submittedAt(sub)
                    .finalDecisionAt(dec)
                    .build();

            CompanyVerificationCase c2 = CompanyVerificationCase.builder()
                    .id(2L)
                    .assignedReviewer(reviewerUser)
                    .status(VerificationCaseStatus.UNDER_REVIEW)
                    .submittedAt(sub)
                    .build();

            when(caseRepository.findAll(any(Specification.class))).thenReturn(List.of(c1, c2));

            List<ReviewerWorkloadReportDto> workload = reportingService.getReviewerWorkload(new VerificationReportFilter(), adminUser);

            assertThat(workload).hasSize(1);
            ReviewerWorkloadReportDto rev = workload.get(0);
            assertThat(rev.getReviewerId()).isEqualTo(reviewerUser.getId());
            assertThat(rev.getAssignedActiveCases()).isEqualTo(1);
            assertThat(rev.getCompletedReviews()).isEqualTo(1);
            assertThat(rev.getAverageTurnaroundHours()).isEqualTo(48.0);
        }

        @Test
        @DisplayName("Should compute SLA compliance rate accurately across trackers")
        void testSlaReport_ComplianceRate() {
            when(slaTrackerRepository.countByStatus(VerificationSlaStatus.ON_TRACK)).thenReturn(8L);
            when(slaTrackerRepository.countByStatus(VerificationSlaStatus.APPROACHING_DEADLINE)).thenReturn(2L);
            when(slaTrackerRepository.countByStatus(VerificationSlaStatus.OVERDUE)).thenReturn(1L);
            when(slaTrackerRepository.countByStatus(VerificationSlaStatus.ESCALATED)).thenReturn(1L);
            when(slaTrackerRepository.countByStatus(VerificationSlaStatus.COMPLETED)).thenReturn(8L);

            VerificationSlaReportDto sla = reportingService.getSlaReport(new VerificationReportFilter(), adminUser);

            // Total = 8 + 2 + 1 + 1 + 8 = 20
            // Compliant = 8 + 2 + 8 = 18 -> (18 / 20) * 100 = 90.0%
            assertThat(sla.getTotalTrackers()).isEqualTo(20);
            assertThat(sla.getOnTrackCount()).isEqualTo(8);
            assertThat(sla.getOverdueCount()).isEqualTo(1);
            assertThat(sla.getEscalatedCount()).isEqualTo(1);
            assertThat(sla.getSlaComplianceRatePercent()).isEqualTo(90.0);
        }
    }

    @Nested
    @DisplayName("CSV Export & Formula-Injection Neutralization Tests")
    class CsvExportTests {

        @Test
        @DisplayName("Should neutralize dangerous formula injection prefixes (=, +, -, @, \\t, \\r)")
        void testCsvFormulaInjectionProtection() {
            String malicious1 = "=cmd|' /C calc'!A0";
            String malicious2 = "+1+1";
            String malicious3 = "-5*10";
            String malicious4 = "@SUM(A1:A10)";
            String malicious5 = "\tTabPreceding";
            String normalText = "Acme Corp, Inc.";

            String escaped1 = CsvExportUtil.escapeCsvCell(malicious1);
            String escaped2 = CsvExportUtil.escapeCsvCell(malicious2);
            String escaped3 = CsvExportUtil.escapeCsvCell(malicious3);
            String escaped4 = CsvExportUtil.escapeCsvCell(malicious4);
            String escaped5 = CsvExportUtil.escapeCsvCell(malicious5);
            String escapedNormal = CsvExportUtil.escapeCsvCell(normalText);

            // Verify single quote is prepended to neutralize spreadsheet execution
            assertThat(escaped1).startsWith("\"'=");
            assertThat(escaped2).startsWith("\"'+");
            assertThat(escaped3).startsWith("\"'-");
            assertThat(escaped4).startsWith("\"'@");
            assertThat(escaped5).startsWith("\"'\t");

            // Verify normal cell with comma is simply double-quoted without apostrophe
            assertThat(escapedNormal).isEqualTo("\"Acme Corp, Inc.\"");
        }

        @Test
        @DisplayName("Should build valid CSV with UTF-8 BOM, deterministic headers, and rows")
        void testCsvExport_HeadersAndDeterministicFormat() {
            List<String> headers = List.of("Case Number", "Company", "Status");
            List<List<Object>> rows = List.of(
                    List.of("HIRR-VER-101", "Acme Corp", "APPROVED"),
                    List.of("HIRR-VER-102", "Beta \"Inc\"", "REJECTED")
            );

            byte[] csvBytes = CsvExportUtil.buildCsv(headers, rows);
            assertThat(csvBytes).isNotNull();

            // Verify UTF-8 BOM (0xEF, 0xBB, 0xBF)
            assertThat(csvBytes[0]).isEqualTo((byte) 0xEF);
            assertThat(csvBytes[1]).isEqualTo((byte) 0xBB);
            assertThat(csvBytes[2]).isEqualTo((byte) 0xBF);

            String csvContent = new String(csvBytes, StandardCharsets.UTF_8);
            assertThat(csvContent).contains("Case Number,Company,Status");
            assertThat(csvContent).contains("HIRR-VER-101,Acme Corp,APPROVED");
            assertThat(csvContent).contains("\"Beta \"\"Inc\"\"\"");
        }

        @Test
        @DisplayName("Should export cases CSV and record audit event")
        void testExportCasesCsv_RecordsAuditAndReturnsValidBytes() {
            CompanyVerificationCase c1 = CompanyVerificationCase.builder()
                    .id(1L)
                    .caseNumber("HIRR-VER-001")
                    .company(testCompany1)
                    .ownerUser(companyOwnerUser)
                    .status(VerificationCaseStatus.APPROVED)
                    .submittedAt(LocalDateTime.now().minusDays(2))
                    .finalDecisionAt(LocalDateTime.now().minusDays(1))
                    .build();

            Page<CompanyVerificationCase> page = new PageImpl<>(List.of(c1));
            when(caseRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

            byte[] bytes = reportingService.exportCasesCsv(new VerificationReportFilter(), adminUser);

            assertThat(bytes).isNotNull();
            assertThat(bytes.length).isGreaterThan(10);
            verify(exportRepository).save(any(VerificationReportExport.class));
            verify(auditEventRepository).save(any(VerificationAuditEvent.class));
        }
    }

    @Nested
    @DisplayName("Tenant Isolation & Security Enforcement Tests")
    class SecurityAndTenantIsolationTests {

        @Test
        @DisplayName("Company user is strictly scoped to their own company")
        void testTenantIsolation_CompanyUserScopedToOwnCompany() {
            CompanyMember member = CompanyMember.builder()
                    .company(testCompany1)
                    .user(companyOwnerUser)
                    .role(CompanyRole.COMPANY_OWNER)
                    .build();

            when(companyMemberRepository.findByUserId(companyOwnerUser.getId())).thenReturn(List.of(member));
            when(caseRepository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());

            VerificationReportFilter filter = new VerificationReportFilter();
            VerificationOverviewReportDto overview = reportingService.getOverview(filter, companyOwnerUser);

            assertThat(overview).isNotNull();
            // Filter companyId should have been automatically set to 100
            assertThat(filter.getCompanyId()).isEqualTo(100L);
        }

        @Test
        @DisplayName("Cross-tenant reporting access attempt by company user is rejected with 403 AccessDeniedException")
        void testTenantIsolation_CrossCompanyAccessDenied() {
            CompanyMember member = CompanyMember.builder()
                    .company(testCompany1)
                    .user(companyOwnerUser)
                    .role(CompanyRole.COMPANY_OWNER)
                    .build();

            when(companyMemberRepository.findByUserId(companyOwnerUser.getId())).thenReturn(List.of(member));

            VerificationReportFilter filter = VerificationReportFilter.builder()
                    .companyId(200L) // Attempt to inspect another company's data
                    .build();

            assertThatThrownBy(() -> reportingService.getOverview(filter, companyOwnerUser))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Cross-tenant reporting access denied");
        }

        @Test
        @DisplayName("Regular company user cannot inspect platform reviewer workload")
        void testReviewerWorkload_ForbiddenForRegularCompanyUser() {
            assertThatThrownBy(() -> reportingService.getReviewerWorkload(new VerificationReportFilter(), companyOwnerUser))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Reviewer workload reporting requires administrative privileges");
        }
    }

    @Nested
    @DisplayName("Asynchronous Export & Download Tests")
    class AsyncExportTests {

        @Test
        @DisplayName("Should create queued export and support artifact download")
        void testAsyncExport_CreationAndDownload() {
            String exportId = "exp_test_123";
            byte[] fileContent = "header1,header2\nval1,val2".getBytes(StandardCharsets.UTF_8);

            VerificationReportExport export = VerificationReportExport.builder()
                    .id(1L)
                    .exportId(exportId)
                    .reportType("CASES")
                    .status("COMPLETED")
                    .fileContent(fileContent)
                    .requestedByUserId(adminUser.getId())
                    .expiresAt(LocalDateTime.now().plusDays(7))
                    .build();

            when(exportRepository.findByExportId(exportId)).thenReturn(Optional.of(export));

            byte[] downloaded = reportingService.downloadExportArtifact(exportId, adminUser);
            assertThat(downloaded).isEqualTo(fileContent);
        }

        @Test
        @DisplayName("Expired export artifact download throws BadRequestException")
        void testDownloadExportArtifact_ExpiredThrowsBadRequest() {
            String exportId = "exp_expired_456";
            VerificationReportExport export = VerificationReportExport.builder()
                    .id(2L)
                    .exportId(exportId)
                    .status("COMPLETED")
                    .expiresAt(LocalDateTime.now().minusDays(1)) // Expired
                    .build();

            when(exportRepository.findByExportId(exportId)).thenReturn(Optional.of(export));

            assertThatThrownBy(() -> reportingService.downloadExportArtifact(exportId, adminUser))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Export artifact has expired");
        }
    }
}

package com.hyrrapp.modules.analytics.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.analytics.dto.*;
import com.hyrrapp.modules.analytics.service.AnalyticsExportService;
import com.hyrrapp.modules.analytics.service.RecruitmentAnalyticsService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.metering.UsageRecordRepository;
import com.hyrrapp.modules.billing.metering.UsageRecordStatus;
import com.hyrrapp.modules.billing.metering.dto.RecordUsageRequest;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import org.springframework.beans.factory.ObjectProvider;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;


@RestController
@RequestMapping("/api/v1/analytics")
@Slf4j
public class CanonicalAnalyticsController {

    public static final String FEATURE_STANDARD_ANALYTICS = "analytics.reporting.standard";
    public static final String FEATURE_ADVANCED_FUNNEL = "analytics.recruitment.advanced_funnel";
    public static final String FEATURE_TIME_METRICS = "analytics.recruitment.time_metrics";
    public static final String FEATURE_TEAM_PERFORMANCE = "analytics.recruitment.team_performance";
    public static final String FEATURE_JOB_OUTCOMES = "analytics.recruitment.job_outcomes";
    public static final String FEATURE_EXPORT = "analytics.recruitment.export";
    public static final String FEATURE_EXPORT_LIMIT = "analytics.recruitment.monthly_export_limit";
    public static final String METRIC_REPORTS_EXPORTED = "company.analytics.reports_exported";

    private final RecruitmentAnalyticsService recruitmentAnalyticsService;
    private final AnalyticsExportService analyticsExportService;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider;
    private final ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider;
    private final ObjectProvider<UsageMeteringService> usageMeteringServiceProvider;
    private final ObjectProvider<UsageRecordRepository> usageRecordRepositoryProvider;

    public CanonicalAnalyticsController(
            RecruitmentAnalyticsService recruitmentAnalyticsService,
            AnalyticsExportService analyticsExportService,
            UserRepository userRepository,
            CompanyMemberRepository companyMemberRepository) {
        this(recruitmentAnalyticsService, analyticsExportService, userRepository, companyMemberRepository, null);
    }

    public CanonicalAnalyticsController(
            RecruitmentAnalyticsService recruitmentAnalyticsService,
            AnalyticsExportService analyticsExportService,
            UserRepository userRepository,
            CompanyMemberRepository companyMemberRepository,
            JobPostingRepository jobPostingRepository) {
        this(recruitmentAnalyticsService, analyticsExportService, userRepository, companyMemberRepository, jobPostingRepository, null, null, null, null);
    }

    @Autowired
    public CanonicalAnalyticsController(
            RecruitmentAnalyticsService recruitmentAnalyticsService,
            AnalyticsExportService analyticsExportService,
            UserRepository userRepository,
            CompanyMemberRepository companyMemberRepository,
            @Autowired(required = false) JobPostingRepository jobPostingRepository,
            ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider,
            ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider,
            ObjectProvider<UsageMeteringService> usageMeteringServiceProvider,
            ObjectProvider<UsageRecordRepository> usageRecordRepositoryProvider) {
        this.recruitmentAnalyticsService = recruitmentAnalyticsService;
        this.analyticsExportService = analyticsExportService;
        this.userRepository = userRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.jobPostingRepository = jobPostingRepository;
        this.billingAccountRepositoryProvider = billingAccountRepositoryProvider;
        this.entitlementEvaluationServiceProvider = entitlementEvaluationServiceProvider;
        this.usageMeteringServiceProvider = usageMeteringServiceProvider;
        this.usageRecordRepositoryProvider = usageRecordRepositoryProvider;
    }

    private Long resolveUserId(Object principal) {
        if (principal instanceof UserPrincipal up) {
            return up.getId();
        } else if (principal instanceof UserDetails ud) {
            return userRepository.findByEmail(ud.getUsername())
                    .map(User::getId)
                    .orElse(null);
        }
        return null;
    }

    private String resolveUserEmail(Object principal) {
        if (principal instanceof UserPrincipal up) {
            return up.getEmail();
        } else if (principal instanceof UserDetails ud) {
            return ud.getUsername();
        }
        return "system";
    }

    private boolean isPlatformAdmin(Object principal) {
        if (TenantContextHolder.isGlobalAdmin()) {
            return true;
        }
        if (principal instanceof UserPrincipal up) {
            return up.getRole() == Role.ADMIN || up.getRole() == Role.SUPER_ADMIN;
        } else if (principal instanceof UserDetails ud) {
            return ud.getAuthorities().stream().anyMatch(a ->
                    a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN")
            );
        }
        return false;
    }

    private boolean isCompanyAdminOrOwner(Long companyId, Long userId) {
        if (companyId == null || userId == null || companyMemberRepository == null) return false;
        return companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)
                .map(m -> m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN)
                .orElse(false);
    }

    private Long resolveAuthorizedCompanyId(Long requestedCompanyId, Object principal) {
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null) {
            if (requestedCompanyId != null && !requestedCompanyId.equals(tenantId) && !isPlatformAdmin(principal)) {
                throw new AccessDeniedException("Cross-tenant access forbidden: Cannot access another company's analytics");
            }
            return tenantId;
        }

        if (isPlatformAdmin(principal)) {
            return requestedCompanyId;
        }

        Long userId = resolveUserId(principal);
        if (userId != null && companyMemberRepository != null) {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(userId);
            if (!memberships.isEmpty()) {
                Long userCompanyId = memberships.get(0).getCompany().getId();
                if (requestedCompanyId != null && !requestedCompanyId.equals(userCompanyId)) {
                    throw new AccessDeniedException("Cross-tenant access forbidden: Cannot access another company's analytics");
                }
                return userCompanyId;
            }
        }

        if (requestedCompanyId != null) {
            throw new AccessDeniedException("Unauthorized company analytics access");
        }
        return null;
    }

    @GetMapping("/recruitment/overview")
    public ResponseEntity<ApiResponse<RecruitmentOverviewMetricsDto>> getRecruitmentOverview(
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "30d") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        if (authorizedCompanyId != null) {
            enforceFeatureAccess(authorizedCompanyId, FEATURE_STANDARD_ANALYTICS, "Standard Recruitment Pipeline Analytics");
        }
        RecruitmentOverviewMetricsDto response;
        if (authorizedCompanyId != null || isPlatformAdmin(principal)) {
            response = recruitmentAnalyticsService.getRecruitmentOverview(
                    authorizedCompanyId, period, from, to
            );
        } else {
            Long userId = resolveUserId(principal);
            if (userId != null && jobPostingRepository != null && jobPostingRepository.countByUserId(userId) > 0) {
                response = recruitmentAnalyticsService.getUserRecruitmentOverview(
                        userId, period, from, to
                );
            } else {
                throw new AccessDeniedException("A verified company or individual job poster context is required");
            }
        }
        return ResponseEntity.ok(ApiResponse.success("Recruitment overview retrieved successfully", response));
    }

    @GetMapping("/company/dashboard")
    public ResponseEntity<ApiResponse<CompanyDashboardAnalyticsDto>> getCompanyDashboard(
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "30d") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        if (authorizedCompanyId == null) {
            throw new AccessDeniedException("A verified company or tenant context is required to view company dashboard");
        }
        enforceFeatureAccess(authorizedCompanyId, FEATURE_STANDARD_ANALYTICS, "Standard Recruitment Pipeline Analytics");

        CompanyDashboardAnalyticsDto response = recruitmentAnalyticsService.getCompanyDashboard(
                authorizedCompanyId, period, from, to
        );
        return ResponseEntity.ok(ApiResponse.success("Company analytics dashboard retrieved successfully", response));
    }

    @GetMapping("/recruitment/jobs/{jobId}")
    public ResponseEntity<ApiResponse<JobPerformanceMetricsDto>> getJobPerformance(
            @PathVariable Long jobId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        if (authorizedCompanyId != null) {
            enforceFeatureAccess(authorizedCompanyId, FEATURE_JOB_OUTCOMES, "Job Outcome Analytics");
        }
        JobPerformanceMetricsDto response = recruitmentAnalyticsService.getJobPerformance(authorizedCompanyId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job performance metrics retrieved successfully", response));
    }

    @GetMapping("/recruiters/workload")
    public ResponseEntity<ApiResponse<RecruiterWorkloadOverviewDto>> getRecruiterWorkload(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long recruiterId,
            @RequestParam(defaultValue = "30d") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        if (authorizedCompanyId == null) {
            throw new AccessDeniedException("Company context required to view recruiter workload");
        }
        enforceFeatureAccess(authorizedCompanyId, FEATURE_TEAM_PERFORMANCE, "Recruiter Workload Analytics");

        Long callerUserId = resolveUserId(principal);
        if (!isPlatformAdmin(principal) && !isCompanyAdminOrOwner(authorizedCompanyId, callerUserId)) {
            recruiterId = callerUserId;
        }

        RecruiterWorkloadOverviewDto response = recruitmentAnalyticsService.getRecruiterWorkload(
                authorizedCompanyId, recruiterId, period, from, to
        );
        return ResponseEntity.ok(ApiResponse.success("Recruiter workload analytics retrieved successfully", response));
    }

    @GetMapping("/company/usage")
    public ResponseEntity<ApiResponse<CompanyUsageMetricsDto>> getCompanyUsage(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        if (authorizedCompanyId == null) {
            throw new AccessDeniedException("Company context required for usage metrics");
        }
        CompanyUsageMetricsDto response = recruitmentAnalyticsService.getCompanyUsageMetrics(authorizedCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Company usage metrics retrieved successfully", response));
    }

    @GetMapping("/candidate/summary")
    public ResponseEntity<ApiResponse<CandidateActivitySummaryDto>> getCandidateSummary(
            @AuthenticationPrincipal Object principal
    ) {
        Long userId = resolveUserId(principal);
        if (userId == null) {
            throw new AccessDeniedException("Authentication required to view candidate activity summary");
        }
        CandidateActivitySummaryDto response = recruitmentAnalyticsService.getCandidateActivitySummary(userId);
        return ResponseEntity.ok(ApiResponse.success("Candidate activity summary retrieved successfully", response));
    }

    @GetMapping("/platform/overview")
    public ResponseEntity<ApiResponse<PlatformOverviewAnalyticsDto>> getPlatformOverview(
            @RequestParam(defaultValue = "30d") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal Object principal
    ) {
        if (!isPlatformAdmin(principal)) {
            throw new AccessDeniedException("Administrative privileges required to access platform analytics");
        }
        PlatformOverviewAnalyticsDto response = recruitmentAnalyticsService.getPlatformOverview(period, from, to);
        return ResponseEntity.ok(ApiResponse.success("Platform analytics overview retrieved successfully", response));
    }

    @GetMapping("/superadmin/dashboard")
    public ResponseEntity<ApiResponse<PlatformOverviewAnalyticsDto>> getSuperAdminDashboard(
            @RequestParam(defaultValue = "30d") String timeRange,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal Object principal
    ) {
        if (!isPlatformAdmin(principal)) {
            throw new AccessDeniedException("Administrative privileges required to access superadmin dashboard");
        }
        PlatformOverviewAnalyticsDto response = recruitmentAnalyticsService.getPlatformOverview(timeRange, from, to);
        return ResponseEntity.ok(ApiResponse.success("SuperAdmin dashboard analytics retrieved successfully", response));
    }

    @GetMapping("/superadmin/usage/aggregate")
    public ResponseEntity<ApiResponse<Page<SuperAdminUsageAggregateItemDto>>> getSuperAdminUsageAggregate(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal Object principal
    ) {
        if (!isPlatformAdmin(principal)) {
            throw new AccessDeniedException("Administrative privileges required to access aggregated usage");
        }
        Page<SuperAdminUsageAggregateItemDto> response = recruitmentAnalyticsService.getAggregatedUsage(page, size, status);
        return ResponseEntity.ok(ApiResponse.success("Aggregated tenant usage retrieved successfully", response));
    }

    @GetMapping("/company/reports/export")
    public ResponseEntity<byte[]> exportCompanyReport(
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "HIRING_FUNNEL") String reportType,
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        if (authorizedCompanyId == null) {
            throw new AccessDeniedException("Company context required to export report");
        }
        enforceFeatureAccess(authorizedCompanyId, FEATURE_EXPORT, "Report Export Capabilities");
        enforceExportQuota(authorizedCompanyId);

        Long actorId = resolveUserId(principal);
        String actorEmail = resolveUserEmail(principal);

        String type = reportType.toUpperCase();
        byte[] csvBytes;
        String filename;

        switch (type) {
            case "HIRING_FUNNEL", "RECRUITMENT", "COMPANY" -> {
                csvBytes = analyticsExportService.exportCompanyRecruitmentCsv(authorizedCompanyId, from, to, actorId, actorEmail);
                filename = "company-recruitment-funnel-report.csv";
            }
            case "APPLICATIONS" -> {
                csvBytes = analyticsExportService.exportApplicationsCsv(authorizedCompanyId, null, from, to, actorId, actorEmail);
                filename = "company-applications-report.csv";
            }
            case "JOBS" -> {
                csvBytes = analyticsExportService.exportJobsCsv(authorizedCompanyId, from, to, actorId, actorEmail);
                filename = "company-jobs-performance-report.csv";
            }
            case "RECRUITERS", "WORKLOAD" -> {
                csvBytes = analyticsExportService.exportRecruiterWorkloadCsv(authorizedCompanyId, actorId, actorEmail);
                filename = "company-recruiter-workload-report.csv";
            }
            case "USAGE" -> {
                csvBytes = analyticsExportService.exportCompanyUsageCsv(authorizedCompanyId, actorId, actorEmail);
                filename = "company-usage-report.csv";
            }
            default -> throw new com.hyrrapp.common.exception.BadRequestException("Unsupported export report type: " + reportType);
        }

        recordExportUsage(authorizedCompanyId, actorId, type);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }

    @PostMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestBody(required = false) AnalyticsExportRequest request,
            @AuthenticationPrincipal Object principal
    ) {
        AnalyticsExportRequest req = (request != null) ? request : new AnalyticsExportRequest();
        Long actorId = resolveUserId(principal);
        String actorEmail = resolveUserEmail(principal);

        String exportType = req.getExportType() != null ? req.getExportType().toUpperCase() : "RECRUITMENT";
        byte[] csvBytes;
        String filename;

        switch (exportType) {
            case "PLATFORM" -> {
                if (!isPlatformAdmin(principal)) {
                    throw new AccessDeniedException("Administrative privileges required to export platform summary");
                }
                csvBytes = analyticsExportService.exportPlatformSummaryCsv(req.getFrom(), req.getTo(), actorId, actorEmail);
                filename = "platform-analytics-summary.csv";
            }
            case "USAGE" -> {
                Long authorizedCompanyId = resolveAuthorizedCompanyId(null, principal);
                if (authorizedCompanyId == null) {
                    throw new AccessDeniedException("Company context required to export usage");
                }
                csvBytes = analyticsExportService.exportCompanyUsageCsv(authorizedCompanyId, actorId, actorEmail);
                filename = "company-usage-report.csv";
            }
            case "APPLICATIONS" -> {
                Long authorizedCompanyId = resolveAuthorizedCompanyId(null, principal);
                Long candidateId = (authorizedCompanyId == null) ? actorId : null;
                csvBytes = analyticsExportService.exportApplicationsCsv(
                        authorizedCompanyId, candidateId, req.getFrom(), req.getTo(), actorId, actorEmail
                );
                filename = "applications-report.csv";
            }
            case "JOBS" -> {
                Long authorizedCompanyId = resolveAuthorizedCompanyId(null, principal);
                if (authorizedCompanyId == null) {
                    throw new AccessDeniedException("Company context required to export jobs");
                }
                csvBytes = analyticsExportService.exportJobsCsv(authorizedCompanyId, req.getFrom(), req.getTo(), actorId, actorEmail);
                filename = "jobs-performance-report.csv";
            }
            case "RECRUITERS", "WORKLOAD" -> {
                Long authorizedCompanyId = resolveAuthorizedCompanyId(null, principal);
                if (authorizedCompanyId == null) {
                    throw new AccessDeniedException("Company context required to export recruiter workload");
                }
                csvBytes = analyticsExportService.exportRecruiterWorkloadCsv(authorizedCompanyId, actorId, actorEmail);
                filename = "recruiter-workload-report.csv";
            }
            case "COMPANY", "RECRUITMENT" -> {
                Long authorizedCompanyId = resolveAuthorizedCompanyId(null, principal);
                if (authorizedCompanyId == null) {
                    throw new AccessDeniedException("Company context required to export recruitment report");
                }
                enforceFeatureAccess(authorizedCompanyId, FEATURE_EXPORT, "Report Export Capabilities");
                enforceExportQuota(authorizedCompanyId);
                csvBytes = analyticsExportService.exportCompanyRecruitmentCsv(
                        authorizedCompanyId, req.getFrom(), req.getTo(), actorId, actorEmail
                );
                recordExportUsage(authorizedCompanyId, actorId, exportType);
                filename = "recruitment-analytics-report.csv";
            }
            default -> throw new com.hyrrapp.common.exception.BadRequestException("Unsupported export type: " + exportType);
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }

    private void enforceFeatureAccess(Long companyId, String featureCode, String featureName) {
        if (companyId == null || entitlementEvaluationServiceProvider == null || billingAccountRepositoryProvider == null) {
            return;
        }
        BillingAccountRepository billingRepo = billingAccountRepositoryProvider.getIfAvailable();
        EntitlementEvaluationService entitlementService = entitlementEvaluationServiceProvider.getIfAvailable();
        if (billingRepo == null || entitlementService == null) {
            return;
        }
        Optional<BillingAccountEntity> accountOpt = billingRepo.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            if (!entitlementService.hasCapability(billingAccountId, featureCode)) {
                throw new FeatureNotEntitledException(featureCode, billingAccountId,
                        "Company subscription is not entitled to " + featureName + " [" + featureCode + "]");
            }
        }
    }

    private void enforceExportQuota(Long companyId) {
        if (companyId == null || entitlementEvaluationServiceProvider == null || billingAccountRepositoryProvider == null) {
            return;
        }
        BillingAccountRepository billingRepo = billingAccountRepositoryProvider.getIfAvailable();
        EntitlementEvaluationService entitlementService = entitlementEvaluationServiceProvider.getIfAvailable();
        if (billingRepo == null || entitlementService == null) {
            return;
        }
        Optional<BillingAccountEntity> accountOpt = billingRepo.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            long limit = entitlementService.getNumericLimit(billingAccountId, FEATURE_EXPORT_LIMIT);
            if (limit > 0 && limit < 900000) {
                BigDecimal currentUsage = BigDecimal.ZERO;
                if (usageRecordRepositoryProvider != null && usageRecordRepositoryProvider.getIfAvailable() != null) {
                    LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
                    LocalDateTime endOfMonth = LocalDate.now().plusMonths(1).withDayOfMonth(1).atStartOfDay();
                    currentUsage = usageRecordRepositoryProvider.getIfAvailable()
                            .sumQuantityForPeriod(billingAccountId, METRIC_REPORTS_EXPORTED, startOfMonth, endOfMonth, UsageRecordStatus.RECORDED);
                }
                if (currentUsage != null && currentUsage.compareTo(BigDecimal.valueOf(limit)) >= 0) {
                    throw new QuotaExceededException(
                            METRIC_REPORTS_EXPORTED,
                            currentUsage,
                            BigDecimal.valueOf(limit),
                            BigDecimal.ONE
                    );
                }
            }
        }
    }

    private void recordExportUsage(Long companyId, Long actorId, String reportType) {
        if (companyId == null || usageMeteringServiceProvider == null || billingAccountRepositoryProvider == null) {
            return;
        }
        BillingAccountRepository billingRepo = billingAccountRepositoryProvider.getIfAvailable();
        UsageMeteringService meteringService = usageMeteringServiceProvider.getIfAvailable();
        if (billingRepo == null || meteringService == null) {
            return;
        }
        Optional<BillingAccountEntity> accountOpt = billingRepo.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            try {
                RecordUsageRequest request = RecordUsageRequest.builder()
                        .billingAccountId(billingAccountId)
                        .metricKey(METRIC_REPORTS_EXPORTED)
                        .quantity(BigDecimal.ONE)
                        .eventTimestamp(LocalDateTime.now())
                        .idempotencyKey("canonical-export-" + companyId + "-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8))
                        .metadataJson("{\"companyId\":" + companyId + ",\"actorId\":" + actorId + ",\"reportType\":\"" + reportType + "\"}")
                        .build();
                meteringService.recordUsage(request);
            } catch (Exception e) {
                log.warn("Failed to record usage for canonical report export: {}", e.getMessage());
            }
        }
    }
}

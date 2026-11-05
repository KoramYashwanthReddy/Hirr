package com.hyrrapp.modules.recruitment.analytics.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recruitment.analytics.dto.*;
import com.hyrrapp.modules.recruitment.analytics.service.RecruitmentAdvancedAnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import org.springframework.beans.factory.annotation.Autowired;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;


import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;

@RestController
@RequireRecruitmentEntitlement("RECRUITMENT_ANALYTICS")
@Slf4j
public class RecruitmentAnalyticsController {

    public static final String FEATURE_STANDARD_ANALYTICS = "analytics.reporting.standard";
    public static final String FEATURE_ADVANCED_FUNNEL = "analytics.recruitment.advanced_funnel";
    public static final String FEATURE_TIME_METRICS = "analytics.recruitment.time_metrics";
    public static final String FEATURE_TEAM_PERFORMANCE = "analytics.recruitment.team_performance";
    public static final String FEATURE_JOB_OUTCOMES = "analytics.recruitment.job_outcomes";
    public static final String FEATURE_EXPORT = "analytics.recruitment.export";
    public static final String FEATURE_EXPORT_LIMIT = "analytics.recruitment.monthly_export_limit";
    public static final String METRIC_REPORTS_EXPORTED = "company.analytics.reports_exported";

    private final RecruitmentAdvancedAnalyticsService analyticsService;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider;
    private final ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider;
    private final ObjectProvider<UsageMeteringService> usageMeteringServiceProvider;
    private final ObjectProvider<UsageRecordRepository> usageRecordRepositoryProvider;

    public RecruitmentAnalyticsController(
            RecruitmentAdvancedAnalyticsService analyticsService,
            UserRepository userRepository,
            CompanyMemberRepository companyMemberRepository) {
        this(analyticsService, userRepository, companyMemberRepository, null, null, null, null);
    }

    @Autowired
    public RecruitmentAnalyticsController(
            RecruitmentAdvancedAnalyticsService analyticsService,
            UserRepository userRepository,
            CompanyMemberRepository companyMemberRepository,
            ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider,
            ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider,
            ObjectProvider<UsageMeteringService> usageMeteringServiceProvider,
            ObjectProvider<UsageRecordRepository> usageRecordRepositoryProvider) {
        this.analyticsService = analyticsService;
        this.userRepository = userRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.billingAccountRepositoryProvider = billingAccountRepositoryProvider;
        this.entitlementEvaluationServiceProvider = entitlementEvaluationServiceProvider;
        this.usageMeteringServiceProvider = usageMeteringServiceProvider;
        this.usageRecordRepositoryProvider = usageRecordRepositoryProvider;
    }

    @GetMapping("/api/v1/recruitment/analytics/funnel")
    public ResponseEntity<ApiResponse<RecruitmentFunnelAnalyticsDto>> getFunnelAnalytics(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        if (jobId != null) {
            enforceFeatureAccess(authorizedCompanyId, FEATURE_ADVANCED_FUNNEL, "Detailed Hiring Funnel Analytics");
        } else {
            enforceFeatureAccess(authorizedCompanyId, FEATURE_STANDARD_ANALYTICS, "Standard Recruitment Pipeline Analytics");
        }
        RecruitmentFunnelAnalyticsDto dto = analyticsService.getFunnelAnalytics(authorizedCompanyId, startDate, endDate, jobId);
        return ResponseEntity.ok(ApiResponse.success("Recruitment funnel analytics retrieved successfully", dto));
    }

    @GetMapping("/api/v1/recruitment/analytics/offers")
    public ResponseEntity<ApiResponse<RecruitmentOfferAnalyticsDto>> getOfferAnalytics(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        enforceFeatureAccess(authorizedCompanyId, FEATURE_JOB_OUTCOMES, "Offer & Hiring Outcome Analytics");
        boolean canViewCompensation = canViewCompensation(authorizedCompanyId, principal);
        RecruitmentOfferAnalyticsDto dto = analyticsService.getOfferAnalytics(authorizedCompanyId, startDate, endDate, canViewCompensation);
        return ResponseEntity.ok(ApiResponse.success("Recruitment offer analytics retrieved successfully", dto));
    }

    @GetMapping("/api/v1/recruitment/analytics/interviews")
    public ResponseEntity<ApiResponse<RecruitmentInterviewAnalyticsDto>> getInterviewAnalytics(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        if (jobId != null) {
            enforceFeatureAccess(authorizedCompanyId, FEATURE_ADVANCED_FUNNEL, "Detailed Interview Funnel Analytics");
        } else {
            enforceFeatureAccess(authorizedCompanyId, FEATURE_STANDARD_ANALYTICS, "Standard Interview Analytics");
        }
        RecruitmentInterviewAnalyticsDto dto = analyticsService.getInterviewAnalytics(authorizedCompanyId, startDate, endDate, jobId);
        return ResponseEntity.ok(ApiResponse.success("Recruitment interview analytics retrieved successfully", dto));
    }

    @GetMapping("/api/v1/recruitment/analytics/durations")
    public ResponseEntity<ApiResponse<RecruitmentDurationMetricsDto>> getDurationMetrics(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        enforceFeatureAccess(authorizedCompanyId, FEATURE_TIME_METRICS, "Recruitment Duration & SLA Analytics");
        RecruitmentDurationMetricsDto dto = analyticsService.getDurationMetrics(authorizedCompanyId, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success("Recruitment duration metrics retrieved successfully", dto));
    }

    @GetMapping("/api/v1/recruitment/analytics/operations")
    public ResponseEntity<ApiResponse<RecruiterOperationalAnalyticsDto>> getOperationalAnalytics(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        enforceFeatureAccess(authorizedCompanyId, FEATURE_TEAM_PERFORMANCE, "Recruiter Operational Analytics");
        RecruiterOperationalAnalyticsDto dto = analyticsService.getOperationalAnalytics(authorizedCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Recruiter operational analytics retrieved successfully", dto));
    }

    @GetMapping("/api/v1/recruitment/analytics/export")
    public ResponseEntity<byte[]> exportAnalyticsReport(
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "FUNNEL") String reportType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        enforceFeatureAccess(authorizedCompanyId, FEATURE_EXPORT, "Report Export Capabilities");
        enforceExportQuota(authorizedCompanyId);

        Long actorId = resolveUserId(principal);
        String actorEmail = resolveUserEmail(principal);

        byte[] csvBytes = analyticsService.exportAnalyticsCsv(
                authorizedCompanyId, reportType, startDate, endDate, actorId, actorEmail
        );

        recordExportUsage(authorizedCompanyId, actorId, reportType);
        String filename = "recruitment-" + reportType.toLowerCase() + "-report.csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }

    @PostMapping("/api/v1/recruitment/analytics/reconcile")
    public ResponseEntity<ApiResponse<String>> reconcileDailyMetrics(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        LocalDate targetDate = (date != null) ? date : LocalDate.now();
        analyticsService.reconcileDailyMetrics(authorizedCompanyId, targetDate);
        return ResponseEntity.ok(ApiResponse.success("Reconciled metrics for date: " + targetDate, "SUCCESS"));
    }

    /**
     * Recruiter UI dashboard endpoint used by /app/recruiter/analytics/analytics.api.js
     */
    @GetMapping("/api/recruiter/analytics")
    public ResponseEntity<RecruitmentAnalyticsSummaryDto> getRecruiterDashboardSummary(
            @RequestParam(defaultValue = "30d") String period,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal Object principal
    ) {
        Long authorizedCompanyId = resolveAuthorizedCompanyId(companyId, principal);
        enforceFeatureAccess(authorizedCompanyId, FEATURE_STANDARD_ANALYTICS, "Standard Recruitment Pipeline Analytics");
        RecruitmentAnalyticsSummaryDto summary = analyticsService.getRecruiterSummary(authorizedCompanyId, period);
        return ResponseEntity.ok(summary);
    }

    private Long resolveAuthorizedCompanyId(Long requestedCompanyId, Object principal) {
        if (TenantContextHolder.isGlobalAdmin() || isPlatformAdmin(principal)) {
            if (requestedCompanyId != null) return requestedCompanyId;
            return TenantContextHolder.getTenantId();
        }

        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null) {
            if (requestedCompanyId != null && !requestedCompanyId.equals(tenantId)) {
                throw new AccessDeniedException("Cross-tenant access forbidden: Cannot access another company's analytics");
            }
            return tenantId;
        }

        Long userId = resolveUserId(principal);
        if (userId != null) {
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
        throw new AccessDeniedException("Company context is required to access recruitment analytics");
    }

    private boolean canViewCompensation(Long companyId, Object principal) {
        if (TenantContextHolder.isGlobalAdmin() || isPlatformAdmin(principal)) {
            return true;
        }
        Long userId = resolveUserId(principal);
        if (userId == null) return false;

        return companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)
                .map(m -> m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN)
                .orElse(Boolean.FALSE);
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
        return "recruiter@hyrrapp.com";
    }

    private boolean isPlatformAdmin(Object principal) {
        if (principal instanceof UserPrincipal up) {
            return up.getRole() == Role.ADMIN || up.getRole() == Role.SUPER_ADMIN;
        } else if (principal instanceof UserDetails ud) {
            return userRepository.findByEmail(ud.getUsername())
                    .map(u -> u.getRole() == Role.ADMIN || u.getRole() == Role.SUPER_ADMIN)
                    .orElse(false);
        }
        return false;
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
                        .idempotencyKey("recruitment-export-" + companyId + "-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8))
                        .metadataJson("{\"companyId\":" + companyId + ",\"actorId\":" + actorId + ",\"reportType\":\"" + reportType + "\"}")
                        .build();
                meteringService.recordUsage(request);
            } catch (Exception e) {
                log.warn("Failed to record usage for recruitment report export: {}", e.getMessage());
            }
        }
    }
}

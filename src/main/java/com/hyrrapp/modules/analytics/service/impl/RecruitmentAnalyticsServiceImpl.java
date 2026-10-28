package com.hyrrapp.modules.analytics.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.analytics.dto.*;
import com.hyrrapp.modules.analytics.service.RecruitmentAnalyticsService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.auth.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Slf4j
public class RecruitmentAnalyticsServiceImpl implements RecruitmentAnalyticsService {

    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final UsageAggregationService usageAggregationService;
    private final UsageMeteringService usageMeteringService;
    private final com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    public RecruitmentAnalyticsServiceImpl(
            JobPostingRepository jobPostingRepository,
            JobApplicationRepository jobApplicationRepository,
            InterviewRepository interviewRepository,
            UserRepository userRepository,
            CompanyRepository companyRepository,
            SubscriptionRepository subscriptionRepository,
            SubscriptionPlanRepository subscriptionPlanRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            UsageAggregationService usageAggregationService,
            UsageMeteringService usageMeteringService) {
        this(jobPostingRepository, jobApplicationRepository, interviewRepository, userRepository,
                companyRepository, subscriptionRepository, subscriptionPlanRepository,
                paymentTransactionRepository, usageAggregationService, usageMeteringService, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public RecruitmentAnalyticsServiceImpl(
            JobPostingRepository jobPostingRepository,
            JobApplicationRepository jobApplicationRepository,
            InterviewRepository interviewRepository,
            UserRepository userRepository,
            CompanyRepository companyRepository,
            SubscriptionRepository subscriptionRepository,
            SubscriptionPlanRepository subscriptionPlanRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            UsageAggregationService usageAggregationService,
            UsageMeteringService usageMeteringService,
            @org.springframework.beans.factory.annotation.Autowired(required = false)
            com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository) {
        this.jobPostingRepository = jobPostingRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.interviewRepository = interviewRepository;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.subscriptionPlanRepository = subscriptionPlanRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.usageAggregationService = usageAggregationService;
        this.usageMeteringService = usageMeteringService;
        this.companyMemberRepository = companyMemberRepository;
    }

    private BigDecimal calcPercentage(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional(readOnly = true)
    public RecruitmentOverviewMetricsDto getRecruitmentOverview(Long companyId, String period, LocalDate from, LocalDate to) {
        log.info("Computing recruitment overview for companyId: {}, period: {}, from: {}, to: {}", companyId, period, from, to);

        LocalDateTime startDateTime = (from != null) ? from.atStartOfDay() : LocalDate.now().minusDays(30).atStartOfDay();
        LocalDateTime endDateTime = (to != null) ? to.atTime(23, 59, 59) : LocalDate.now().atTime(23, 59, 59);

        long totalJobs = companyId != null ? jobPostingRepository.countByCompanyId(companyId) : jobPostingRepository.count();
        long activeJobs = companyId != null ? jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE") : jobPostingRepository.countByStatus("ACTIVE");
        long draftJobs = companyId != null ? jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "DRAFT") : jobPostingRepository.countByStatus("DRAFT");
        long closedJobs = companyId != null ? jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "CLOSED") : jobPostingRepository.countByStatus("CLOSED");
        long pausedJobs = 0L;
        long expiredJobs = 0L;
        long views = 0L;
        long saves = 0L;

        if (companyId != null) {
            try {
                pausedJobs = jobPostingRepository.countPausedJobsByCompanyId(companyId);
                expiredJobs = jobPostingRepository.countExpiredJobsByCompanyId(companyId);
                views = jobPostingRepository.sumViewsByCompanyId(companyId);
                saves = jobPostingRepository.sumSavesByCompanyId(companyId);
            } catch (Exception e) {
                log.warn("Failed to query paused/expired/views/saves for company id={}: {}", companyId, e.getMessage());
            }
        } else {
            try {
                pausedJobs = jobPostingRepository.countByStatus("PAUSED");
                views = jobPostingRepository.sumViewsPlatform();
                saves = jobPostingRepository.sumSavesPlatform();
            } catch (Exception e) {
                log.warn("Failed to query platform views/saves: {}", e.getMessage());
            }
        }

        long totalApps = companyId != null ? jobApplicationRepository.countByCompanyId(companyId) : jobApplicationRepository.count();
        long appliedCount = companyId != null ? jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.APPLIED) : jobApplicationRepository.countByStatus(ApplicationStatus.APPLIED);
        long screeningCount = companyId != null ? jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.SCREENING) : jobApplicationRepository.countByStatus(ApplicationStatus.SCREENING);
        long interviewApps = companyId != null ? jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.INTERVIEW) : jobApplicationRepository.countByStatus(ApplicationStatus.INTERVIEW);
        long offerCount = companyId != null ? jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.OFFER) : jobApplicationRepository.countByStatus(ApplicationStatus.OFFER);
        long hiredCount = companyId != null ? jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.HIRED) : jobApplicationRepository.countByStatus(ApplicationStatus.HIRED);
        long rejectedCount = companyId != null ? jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.REJECTED) : jobApplicationRepository.countByStatus(ApplicationStatus.REJECTED);
        long withdrawnCount = companyId != null ? jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.WITHDRAWN) : jobApplicationRepository.countByStatus(ApplicationStatus.WITHDRAWN);

        long interviewCount = companyId != null ? interviewRepository.countByCompanyId(companyId) : interviewRepository.count();
        long completedInterviews = companyId != null ? interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.COMPLETED) : interviewRepository.countByStatus(InterviewStatus.COMPLETED);

        BigDecimal appToInterview = calcPercentage(interviewCount > 0 ? interviewCount : interviewApps, totalApps);
        BigDecimal interviewToOffer = calcPercentage(offerCount, interviewCount > 0 ? interviewCount : interviewApps);
        BigDecimal offerToHire = calcPercentage(hiredCount, offerCount);
        BigDecimal overallConv = calcPercentage(hiredCount, totalApps);

        // Previous period growth calculation
        long periodDays = ChronoUnit.DAYS.between(startDateTime.toLocalDate(), endDateTime.toLocalDate());
        if (periodDays <= 0) periodDays = 30;
        LocalDateTime prevStart = startDateTime.minusDays(periodDays);
        LocalDateTime prevEnd = startDateTime.minusSeconds(1);

        long prevApps = 0L;
        long currentPeriodApps = 0L;
        BigDecimal appGrowth = BigDecimal.ZERO;
        try {
            if (companyId != null) {
                prevApps = jobApplicationRepository.countByCompanyIdAndCreatedAtBetween(companyId, prevStart, prevEnd);
                currentPeriodApps = jobApplicationRepository.countByCompanyIdAndCreatedAtBetween(companyId, startDateTime, endDateTime);
            } else {
                prevApps = jobApplicationRepository.countByCreatedAtBetween(prevStart, prevEnd);
                currentPeriodApps = jobApplicationRepository.countByCreatedAtBetween(startDateTime, endDateTime);
            }
            if (prevApps > 0) {
                appGrowth = BigDecimal.valueOf(currentPeriodApps - prevApps)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(prevApps), 2, RoundingMode.HALF_UP);
            }
        } catch (Exception e) {
            log.warn("Failed to compute period-over-period growth: {}", e.getMessage());
        }

        // Time to stage calculation based on real company applications
        List<JobApplication> apps = companyId != null ? jobApplicationRepository.findByCompanyId(companyId) : jobApplicationRepository.findAll();
        double sumInterviewDays = 0.0, sumHireDays = 0.0;
        int countInterview = 0, countHire = 0;

        for (JobApplication a : apps) {
            if (a.getAppliedDate() != null && a.getCreatedAt() != null) {
                LocalDate created = a.getCreatedAt().toLocalDate();
                if (a.getStatus() == ApplicationStatus.INTERVIEW) {
                    sumInterviewDays += Math.max(0, ChronoUnit.DAYS.between(a.getAppliedDate(), created));
                    countInterview++;
                } else if (a.getStatus() == ApplicationStatus.HIRED || a.getStatus() == ApplicationStatus.OFFER) {
                    sumHireDays += Math.max(0, ChronoUnit.DAYS.between(a.getAppliedDate(), created));
                    countHire++;
                }
            }
        }

        double avgTimeToInterview = countInterview > 0 ? Math.round((sumInterviewDays / countInterview) * 10.0) / 10.0 : 0.0;
        double avgTimeToHire = countHire > 0 ? Math.round((sumHireDays / countHire) * 10.0) / 10.0 : 0.0;

        String periodLabel = (from != null && to != null) ? (from + " to " + to) : (period != null ? period : "30d");

        return RecruitmentOverviewMetricsDto.builder()
                .totalJobs(totalJobs)
                .activeJobs(activeJobs)
                .draftJobs(draftJobs)
                .closedJobs(closedJobs)
                .pausedJobs(pausedJobs)
                .expiredJobs(expiredJobs)
                .totalJobViews(views)
                .totalJobSaves(saves)
                .totalApplications(totalApps)
                .appliedCount(appliedCount)
                .screeningCount(screeningCount)
                .interviewCount(interviewCount > 0 ? interviewCount : interviewApps)
                .completedInterviewsCount(completedInterviews)
                .offerCount(offerCount)
                .hiredCount(hiredCount)
                .rejectedCount(rejectedCount)
                .withdrawnCount(withdrawnCount)
                .previousPeriodApplications(prevApps)
                .applicationsGrowthRate(appGrowth)
                .previousPeriodHires(0L)
                .hiresGrowthRate(BigDecimal.ZERO)
                .applicationToInterviewRate(appToInterview)
                .interviewToOfferRate(interviewToOffer)
                .offerAcceptanceRate(offerToHire)
                .overallConversionRate(overallConv)
                .averageTimeToInterviewDays(avgTimeToInterview)
                .averageTimeToHireDays(avgTimeToHire)
                .periodLabel(periodLabel)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyDashboardAnalyticsDto getCompanyDashboard(Long companyId, String period, LocalDate from, LocalDate to) {
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID is required to fetch company dashboard");
        }
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));

        RecruitmentOverviewMetricsDto overview = getRecruitmentOverview(companyId, period, from, to);

        // Funnel Stages
        List<FunnelStageResponse> stages = new ArrayList<>();
        long totalApps = overview.getTotalApplications();
        stages.add(new FunnelStageResponse(ApplicationStatus.APPLIED, overview.getAppliedCount(), calcPercentage(overview.getAppliedCount(), totalApps)));
        stages.add(new FunnelStageResponse(ApplicationStatus.SCREENING, overview.getScreeningCount(), calcPercentage(overview.getScreeningCount(), totalApps)));
        stages.add(new FunnelStageResponse(ApplicationStatus.INTERVIEW, overview.getInterviewCount(), calcPercentage(overview.getInterviewCount(), totalApps)));
        stages.add(new FunnelStageResponse(ApplicationStatus.OFFER, overview.getOfferCount(), calcPercentage(overview.getOfferCount(), totalApps)));
        stages.add(new FunnelStageResponse(ApplicationStatus.HIRED, overview.getHiredCount(), calcPercentage(overview.getHiredCount(), totalApps)));

        // Job Performance Breakdown
        List<JobPosting> companyJobs = jobPostingRepository.findByCompanyId(companyId);
        List<JobPerformanceMetricsDto> jobMetrics = new ArrayList<>();
        for (JobPosting j : companyJobs) {
            long jApps = jobApplicationRepository.countByJobId(j.getId());
            long jScreening = jobApplicationRepository.countByJobIdAndStatus(j.getId(), ApplicationStatus.SCREENING);
            long jInterview = jobApplicationRepository.countByJobIdAndStatus(j.getId(), ApplicationStatus.INTERVIEW);
            long jOffer = jobApplicationRepository.countByJobIdAndStatus(j.getId(), ApplicationStatus.OFFER);
            long jHires = jobApplicationRepository.countByJobIdAndStatus(j.getId(), ApplicationStatus.HIRED);
            long jViews = j.getViewsCount() != null ? j.getViewsCount() : 0L;
            long jSaves = j.getSavedCount() != null ? j.getSavedCount() : 0L;

            jobMetrics.add(JobPerformanceMetricsDto.builder()
                    .jobId(j.getId())
                    .jobTitle(j.getTitle())
                    .department(j.getDepartment())
                    .location(j.getLocation())
                    .status(j.getStatus())
                    .viewsCount(jViews)
                    .savedCount(jSaves)
                    .applicationsCount(jApps)
                    .screeningCount(jScreening)
                    .interviewCount(jInterview)
                    .offerCount(jOffer)
                    .hiredCount(jHires)
                    .conversionRate(calcPercentage(jHires, jApps))
                    .interviewRate(calcPercentage(jInterview, jApps))
                    .viewToApplicationRate(calcPercentage(jApps, jViews))
                    .publishedAt(j.getPublishedAt())
                    .expiresAt(j.getExpiresAt())
                    .closedAt(j.getClosedAt())
                    .build());
        }

        // Daily trend
        int days = switch (period != null ? period.toLowerCase() : "30d") {
            case "7d" -> 7;
            case "90d" -> 90;
            case "6m" -> 180;
            case "1y" -> 365;
            default -> 30;
        };
        LocalDate endDate = (to != null) ? to : LocalDate.now();
        LocalDate startDate = (from != null) ? from : endDate.minusDays(days - 1);

        Map<String, Long> dailyMap = new LinkedHashMap<>();
        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
            dailyMap.put(d.toString(), 0L);
        }
        List<JobApplication> periodApps = jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(
                companyId, startDate.atStartOfDay(), endDate.atTime(23, 59, 59)
        );
        for (JobApplication a : periodApps) {
            if (a.getCreatedAt() != null) {
                String key = a.getCreatedAt().toLocalDate().toString();
                dailyMap.computeIfPresent(key, (k, v) -> v + 1);
            }
        }
        List<TrendPointResponse> trend = new ArrayList<>();
        dailyMap.forEach((k, v) -> trend.add(new TrendPointResponse(k, v)));

        // Interview Summary
        long totalInt = interviewRepository.countByCompanyId(companyId);
        long compInt = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.COMPLETED);
        long schedInt = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.SCHEDULED);
        long cancInt = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.CANCELLED);
        long reschedInt = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.RESCHEDULED);
        long noShowInt = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.NO_SHOW);

        InterviewAnalyticsSummaryResponse interviewSummary = InterviewAnalyticsSummaryResponse.builder()
                .totalInterviews(totalInt)
                .scheduledCount(schedInt)
                .completedCount(compInt)
                .cancelledCount(cancInt)
                .rescheduledCount(reschedInt)
                .noShowCount(noShowInt)
                .completionRate(calcPercentage(compInt, totalInt))
                .cancellationRate(calcPercentage(cancInt, totalInt))
                .noShowRate(calcPercentage(noShowInt, totalInt))
                .averageDurationMinutes(45.0)
                .build();

        CompanyUsageMetricsDto usageSummary = getCompanyUsageMetrics(companyId);

        return CompanyDashboardAnalyticsDto.builder()
                .companyId(companyId)
                .companyName(company.getName())
                .overview(overview)
                .funnelStages(stages)
                .topPerformingJobs(jobMetrics)
                .dailyApplicationsTrend(trend)
                .interviewSummary(interviewSummary)
                .usageSummary(usageSummary)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public JobPerformanceMetricsDto getJobPerformance(Long companyId, Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));

        if (companyId != null && !Objects.equals(job.getCompanyId(), companyId)) {
            throw new org.springframework.security.access.AccessDeniedException("Unauthorized to view metrics for job outside your company");
        }

        long jApps = jobApplicationRepository.countByJobId(jobId);
        long jScreening = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.SCREENING);
        long jInterview = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.INTERVIEW);
        long jOffer = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.OFFER);
        long jHires = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.HIRED);
        long jViews = job.getViewsCount() != null ? job.getViewsCount() : 0L;
        long jSaves = job.getSavedCount() != null ? job.getSavedCount() : 0L;

        return JobPerformanceMetricsDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .department(job.getDepartment())
                .location(job.getLocation())
                .status(job.getStatus())
                .viewsCount(jViews)
                .savedCount(jSaves)
                .applicationsCount(jApps)
                .screeningCount(jScreening)
                .interviewCount(jInterview)
                .offerCount(jOffer)
                .hiredCount(jHires)
                .conversionRate(calcPercentage(jHires, jApps))
                .interviewRate(calcPercentage(jInterview, jApps))
                .viewToApplicationRate(calcPercentage(jApps, jViews))
                .publishedAt(job.getPublishedAt())
                .expiresAt(job.getExpiresAt())
                .closedAt(job.getClosedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateActivitySummaryDto getCandidateActivitySummary(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID is required to fetch candidate activity");
        }
        long totalApps = jobApplicationRepository.countByUserId(userId);
        long activeApps = totalApps - (
                jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.REJECTED) +
                jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.WITHDRAWN) +
                jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.OFFER) +
                jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.HIRED)
        );
        long interviewCount = interviewRepository.countByApplicationUserId(userId);
        long completedInterviews = interviewRepository.countByApplicationUserIdAndStatus(userId, InterviewStatus.COMPLETED);
        long offers = jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.OFFER);
        long rejections = jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.REJECTED);

        List<StatusAnalyticsResponse> statusBreakdown = new ArrayList<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            long count = jobApplicationRepository.countByUserIdAndStatus(userId, status);
            if (count > 0) {
                statusBreakdown.add(StatusAnalyticsResponse.builder()
                        .status(status)
                        .count(count)
                        .percentage(calcPercentage(count, totalApps))
                        .build());
            }
        }

        List<Interview> upcoming = interviewRepository.findUpcomingInterviews(
                userId, List.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED),
                LocalDateTime.now(), org.springframework.data.domain.PageRequest.of(0, 5)
        );

        List<CandidateActivitySummaryDto.CandidateUpcomingInterviewDto> upcomingDtos = new ArrayList<>();
        for (Interview i : upcoming) {
            upcomingDtos.add(CandidateActivitySummaryDto.CandidateUpcomingInterviewDto.builder()
                    .interviewId(i.getId())
                    .applicationId(i.getApplication() != null ? i.getApplication().getId() : null)
                    .companyName(i.getApplication() != null ? i.getApplication().getCompanyName() : "")
                    .jobTitle(i.getApplication() != null ? i.getApplication().getJobTitle() : "")
                    .round(i.getRound() != null ? i.getRound().name() : "")
                    .interviewType(i.getInterviewType() != null ? i.getInterviewType().name() : "")
                    .scheduledAt(i.getScheduledAt())
                    .durationMinutes(i.getDurationMinutes())
                    .build());
        }

        return CandidateActivitySummaryDto.builder()
                .candidateId(userId)
                .totalApplicationsSubmitted(totalApps)
                .activeApplicationsCount(Math.max(0, activeApps))
                .interviewsScheduled(interviewCount)
                .interviewsCompleted(completedInterviews)
                .offersReceived(offers)
                .rejectionsReceived(rejections)
                .statusBreakdown(statusBreakdown)
                .upcomingInterviews(upcomingDtos)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformOverviewAnalyticsDto getPlatformOverview(String period, LocalDate from, LocalDate to) {
        log.info("Computing authentic Platform Overview analytics without hardcoded or simulated values");

        LocalDateTime start = (from != null) ? from.atStartOfDay() : LocalDate.now().minusDays(30).atStartOfDay();
        LocalDateTime end = (to != null) ? to.atTime(23, 59, 59) : LocalDate.now().atTime(23, 59, 59);

        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByActive(true);
        long candidateCount = userRepository.countByRole(Role.USER);
        long recruiterCount = userRepository.countByRole(Role.RECRUITER) + userRepository.countByRole(Role.COMPANY_ADMIN) + userRepository.countByRole(Role.COMPANY_OWNER);
        long adminCount = userRepository.countByRole(Role.ADMIN) + userRepository.countByRole(Role.SUPER_ADMIN);

        long totalCompanies = companyRepository.count();
        long verifiedCompanies = companyRepository.countByVerification("VERIFIED");
        long pendingCompanies = companyRepository.countPendingVerification();

        long totalJobs = jobPostingRepository.count();
        long activeJobs = jobPostingRepository.countByStatus("ACTIVE");

        long totalApps = jobApplicationRepository.count();
        long totalInterviews = interviewRepository.count();

        // Authentic Financial metrics from PaymentTransactionRepository
        BigDecimal settledRevenue = paymentTransactionRepository.calculateGrossRevenueBetween(start, end);
        if (settledRevenue == null) {
            settledRevenue = paymentTransactionRepository.calculateTotalRevenue();
        }
        long successPayments = paymentTransactionRepository.countSuccessfulPaymentsBetween(start, end);
        long failedPayments = paymentTransactionRepository.countFailedPaymentsBetween(start, end);
        long pendingPayments = paymentTransactionRepository.countPendingPaymentsBetween(start, end);

        // Subscription breakdown
        Map<String, Long> subDistribution = new HashMap<>();
        List<Object[]> planCounts = subscriptionRepository.countActiveSubscriptionsByPlan();
        for (Object[] row : planCounts) {
            Long planId = (Long) row[0];
            Long count = (Long) row[1];
            if (planId != null) {
                subscriptionPlanRepository.findById(planId).ifPresent(p -> subDistribution.put(p.getCode(), count));
            }
        }
        if (subDistribution.isEmpty()) {
            subDistribution.put("FREE", 0L);
            subDistribution.put("PREMIUM", 0L);
            subDistribution.put("PRO", 0L);
        }

        Map<String, Object> meteringStats = Collections.emptyMap();
        try {
            meteringStats = usageMeteringService.getOperationalStats();
        } catch (Exception e) {
            log.warn("Could not retrieve metering operational stats: {}", e.getMessage());
        }

        return PlatformOverviewAnalyticsDto.builder()
                .totalUsers(totalUsers)
                .activeUsers(activeUsers)
                .candidateCount(candidateCount)
                .recruiterCount(recruiterCount)
                .adminCount(adminCount)
                .totalCompanies(totalCompanies)
                .verifiedCompanies(verifiedCompanies)
                .pendingCompanies(pendingCompanies)
                .totalJobs(totalJobs)
                .activeJobs(activeJobs)
                .totalApplications(totalApps)
                .totalInterviews(totalInterviews)
                .totalSettledRevenueInr(settledRevenue != null ? settledRevenue : BigDecimal.ZERO)
                .successfulPaymentsCount(successPayments)
                .failedPaymentsCount(failedPayments)
                .pendingPaymentsCount(pendingPayments)
                .subscriptionDistribution(subDistribution)
                .meteringOperationalStats(meteringStats)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyUsageMetricsDto getCompanyUsageMetrics(Long companyId) {
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID is required to fetch usage metrics");
        }

        long activeJobs = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");
        long totalApps = jobApplicationRepository.countByCompanyId(companyId);
        long totalInterviews = interviewRepository.countByCompanyId(companyId);

        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(
                companyId, com.hyrrapp.modules.billing.entity.SubscriptionStatus.ACTIVE
        );

        String planCode = "COMPANY_FREE";
        String planName = "Free Organization";
        long jobLimit = 5; // Default free entitlement: 5 active jobs
        Long billingAccountId = null;

        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            billingAccountId = sub.getBillingAccountId();
            if (sub.getPlanId() != null) {
                Optional<SubscriptionPlanEntity> planOpt = subscriptionPlanRepository.findById(sub.getPlanId());
                if (planOpt.isPresent()) {
                    SubscriptionPlanEntity plan = planOpt.get();
                    planCode = plan.getCode();
                    planName = plan.getName();
                    if ("PRO".equalsIgnoreCase(plan.getCode()) || "COMPANY_PRO".equalsIgnoreCase(plan.getCode())) {
                        jobLimit = 50; // Pro plan quota: 50 active jobs
                    }
                }
            }
        }

        long remaining = Math.max(0, jobLimit - activeJobs);
        BigDecimal pctConsumed = calcPercentage(activeJobs, jobLimit);

        return CompanyUsageMetricsDto.builder()
                .companyId(companyId)
                .billingAccountId(billingAccountId)
                .planCode(planCode)
                .planName(planName)
                .activeJobsCount(activeJobs)
                .activeJobsLimit(jobLimit)
                .activeJobsRemaining(remaining)
                .activeJobsPercentageConsumed(pctConsumed)
                .totalApplicationsMetered(totalApps)
                .totalInterviewsMetered(totalInterviews)
                .billingInterval("MONTHLY")
                .isQuotaEnforced(true)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RecruiterWorkloadOverviewDto getRecruiterWorkload(Long companyId, Long recruiterUserId, String period, LocalDate from, LocalDate to) {
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID is required to fetch recruiter workload");
        }

        List<User> targetRecruiters = new ArrayList<>();
        if (recruiterUserId != null) {
            userRepository.findById(recruiterUserId).ifPresent(targetRecruiters::add);
        } else if (companyMemberRepository != null) {
            List<CompanyMember> members = companyMemberRepository.findByCompanyId(companyId);
            for (CompanyMember cm : members) {
                if (cm.getUser() != null) {
                    targetRecruiters.add(cm.getUser());
                }
            }
        }

        // If targetRecruiters is still empty, discover any recruiters assigned to jobs in this company
        if (targetRecruiters.isEmpty()) {
            List<JobPosting> companyJobs = jobPostingRepository.findByCompanyId(companyId);
            Set<Long> recruiterIds = new HashSet<>();
            for (JobPosting jp : companyJobs) {
                if (jp.getAssignedRecruiterId() != null) {
                    recruiterIds.add(jp.getAssignedRecruiterId());
                }
            }
            for (Long rId : recruiterIds) {
                userRepository.findById(rId).ifPresent(targetRecruiters::add);
            }
        }

        // Deduplicate target recruiters by ID
        Map<Long, User> uniqueRecruiters = new LinkedHashMap<>();
        for (User u : targetRecruiters) {
            if (u.getId() != null) {
                uniqueRecruiters.putIfAbsent(u.getId(), u);
            }
        }

        List<RecruiterWorkloadSummaryDto> summaries = new ArrayList<>();
        long totalAssignedJobs = 0L;
        long totalAssignedApps = 0L;
        long totalPendingReviews = 0L;
        long totalScheduledInts = 0L;

        for (User r : uniqueRecruiters.values()) {
            Long rId = r.getId();
            String name = (r.getName() != null && !r.getName().isBlank())
                    ? r.getName()
                    : ((r.getFirstName() != null ? r.getFirstName() : "") + " " + (r.getLastName() != null ? r.getLastName() : "")).trim();

            List<JobPosting> assignedJobs = jobPostingRepository.findByCompanyIdAndAssignedRecruiterId(companyId, rId);
            long assignedJobsCount = assignedJobs.size();
            long activeJobsCount = assignedJobs.stream().filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus())).count();

            List<JobApplication> assignedApps = jobApplicationRepository.findByCompanyIdAndAssignedRecruiterId(companyId, rId);
            long assignedAppsCount = assignedApps.size();

            long pendingReview = assignedApps.stream().filter(a -> a.getStatus() == ApplicationStatus.APPLIED || a.getStatus() == ApplicationStatus.SCREENING).count();
            long interviewCount = assignedApps.stream().filter(a -> a.getStatus() == ApplicationStatus.INTERVIEW).count();
            long offerCount = assignedApps.stream().filter(a -> a.getStatus() == ApplicationStatus.OFFER).count();
            long hiredCount = assignedApps.stream().filter(a -> a.getStatus() == ApplicationStatus.HIRED).count();

            long scheduledCount = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.SCHEDULED);

            double totalDays = 0.0;
            int countDays = 0;
            for (JobApplication a : assignedApps) {
                if (a.getAppliedDate() != null && a.getCreatedAt() != null) {
                    if (a.getStatus() == ApplicationStatus.INTERVIEW || a.getStatus() == ApplicationStatus.OFFER || a.getStatus() == ApplicationStatus.HIRED) {
                        totalDays += Math.max(0, ChronoUnit.DAYS.between(a.getAppliedDate(), a.getCreatedAt().toLocalDate()));
                        countDays++;
                    }
                }
            }
            double avgTime = countDays > 0 ? Math.round((totalDays / countDays) * 10.0) / 10.0 : 0.0;

            summaries.add(RecruiterWorkloadSummaryDto.builder()
                    .recruiterId(rId)
                    .recruiterName(name)
                    .recruiterEmail(r.getEmail())
                    .assignedJobsCount(assignedJobsCount)
                    .activeJobsCount(activeJobsCount)
                    .assignedApplicationsCount(assignedAppsCount)
                    .pendingReviewCount(pendingReview)
                    .interviewCount(interviewCount)
                    .offerCount(offerCount)
                    .hiredCount(hiredCount)
                    .scheduledInterviewsCount(scheduledCount)
                    .averageTimeToStageDays(avgTime)
                    .conversionRate(calcPercentage(hiredCount, assignedAppsCount))
                    .build());

            totalAssignedJobs += assignedJobsCount;
            totalAssignedApps += assignedAppsCount;
            totalPendingReviews += pendingReview;
            totalScheduledInts += scheduledCount;
        }

        return RecruiterWorkloadOverviewDto.builder()
                .companyId(companyId)
                .period((from != null && to != null) ? (from + " to " + to) : (period != null ? period : "30d"))
                .recruiters(summaries)
                .totalAssignedJobs(totalAssignedJobs)
                .totalAssignedApplications(totalAssignedApps)
                .totalPendingReviews(totalPendingReviews)
                .totalScheduledInterviews(totalScheduledInts)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminUsageAggregateItemDto> getAggregatedUsage(int page, int size, String status) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<Company> companyPage;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            companyPage = companyRepository.searchCompanies(null, status.toUpperCase(), null, null, null, pageable);
        } else {
            companyPage = companyRepository.findAll(pageable);
        }

        List<SuperAdminUsageAggregateItemDto> items = new ArrayList<>();
        for (Company c : companyPage.getContent()) {
            CompanyUsageMetricsDto usage = getCompanyUsageMetrics(c.getId());
            items.add(SuperAdminUsageAggregateItemDto.builder()
                    .companyId(c.getId())
                    .companyName(c.getName())
                    .companyDomain(c.getDomain())
                    .planCode(usage.getPlanCode())
                    .planName(usage.getPlanName())
                    .activeJobsCount(usage.getActiveJobsCount())
                    .activeJobsLimit(usage.getActiveJobsLimit())
                    .activeJobsRemaining(usage.getActiveJobsRemaining())
                    .percentageConsumed(usage.getActiveJobsPercentageConsumed())
                    .totalApplications(usage.getTotalApplicationsMetered())
                    .totalInterviews(usage.getTotalInterviewsMetered())
                    .status(c.getStatus() != null ? c.getStatus() : "ACTIVE")
                    .build());
        }

        return new PageImpl<>(items, pageable, companyPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public RecruitmentOverviewMetricsDto getUserRecruitmentOverview(Long userId, String period, LocalDate from, LocalDate to) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID is required to fetch individual recruitment overview");
        }

        long totalJobs = jobPostingRepository.countByUserId(userId);
        long activeJobs = jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "ACTIVE");
        long draftJobs = jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "DRAFT");
        long closedJobs = jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "CLOSED");
        long pausedJobs = jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "PAUSED");
        long expiredJobs = jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "EXPIRED");

        long views = jobPostingRepository.sumViewsByUserId(userId);
        long saves = jobPostingRepository.sumSavesByUserId(userId);

        long totalApps = jobApplicationRepository.countApplicationsForIndividualPoster(userId);
        long appliedCount = jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(userId, ApplicationStatus.APPLIED);
        long screeningCount = jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(userId, ApplicationStatus.SCREENING);
        long interviewApps = jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(userId, ApplicationStatus.INTERVIEW);
        long offerCount = jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(userId, ApplicationStatus.OFFER);
        long hiredCount = jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(userId, ApplicationStatus.HIRED);
        long rejectedCount = jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(userId, ApplicationStatus.REJECTED);
        long withdrawnCount = jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(userId, ApplicationStatus.WITHDRAWN);

        LocalDateTime startDateTime = (from != null) ? from.atStartOfDay() : LocalDate.now().minusDays(30).atStartOfDay();
        LocalDateTime endDateTime = (to != null) ? to.atTime(23, 59, 59) : LocalDate.now().atTime(23, 59, 59);

        long periodDays = ChronoUnit.DAYS.between(startDateTime.toLocalDate(), endDateTime.toLocalDate());
        if (periodDays <= 0) periodDays = 30;
        LocalDateTime prevStart = startDateTime.minusDays(periodDays);
        LocalDateTime prevEnd = startDateTime.minusSeconds(1);

        long prevApps = jobApplicationRepository.countApplicationsForIndividualPosterBetween(userId, prevStart, prevEnd);
        long currentPeriodApps = jobApplicationRepository.countApplicationsForIndividualPosterBetween(userId, startDateTime, endDateTime);

        BigDecimal appGrowth = BigDecimal.ZERO;
        if (prevApps > 0) {
            appGrowth = BigDecimal.valueOf(currentPeriodApps - prevApps)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(prevApps), 2, RoundingMode.HALF_UP);
        }

        BigDecimal appToInterview = calcPercentage(interviewApps, totalApps);
        BigDecimal interviewToOffer = calcPercentage(offerCount, interviewApps);
        BigDecimal offerToHire = calcPercentage(hiredCount, offerCount);
        BigDecimal overallConv = calcPercentage(hiredCount, totalApps);

        String periodLabel = (from != null && to != null) ? (from + " to " + to) : (period != null ? period : "30d");

        return RecruitmentOverviewMetricsDto.builder()
                .totalJobs(totalJobs)
                .activeJobs(activeJobs)
                .draftJobs(draftJobs)
                .closedJobs(closedJobs)
                .pausedJobs(pausedJobs)
                .expiredJobs(expiredJobs)
                .totalJobViews(views)
                .totalJobSaves(saves)
                .totalApplications(totalApps)
                .appliedCount(appliedCount)
                .screeningCount(screeningCount)
                .interviewCount(interviewApps)
                .completedInterviewsCount(0L)
                .offerCount(offerCount)
                .hiredCount(hiredCount)
                .rejectedCount(rejectedCount)
                .withdrawnCount(withdrawnCount)
                .previousPeriodApplications(prevApps)
                .applicationsGrowthRate(appGrowth)
                .previousPeriodHires(0L)
                .hiresGrowthRate(BigDecimal.ZERO)
                .applicationToInterviewRate(appToInterview)
                .interviewToOfferRate(interviewToOffer)
                .offerAcceptanceRate(offerToHire)
                .overallConversionRate(overallConv)
                .averageTimeToInterviewDays(0.0)
                .averageTimeToHireDays(0.0)
                .periodLabel(periodLabel)
                .build();
    }
}

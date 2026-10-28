package com.hyrrapp.modules.analytics.service.impl;

import com.hyrrapp.modules.analytics.dto.JobPerformanceMetricsDto;
import com.hyrrapp.modules.analytics.dto.PlatformOverviewAnalyticsDto;
import com.hyrrapp.modules.analytics.dto.RecruitmentOverviewMetricsDto;
import com.hyrrapp.modules.analytics.dto.CompanyUsageMetricsDto;
import com.hyrrapp.modules.analytics.service.AnalyticsExportService;
import com.hyrrapp.modules.analytics.service.RecruitmentAnalyticsService;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnalyticsExportServiceImpl implements AnalyticsExportService {

    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostingRepository jobPostingRepository;
    private final RecruitmentAnalyticsService recruitmentAnalyticsService;
    private final SuperAdminAuditLogService superAdminAuditLogService;

    @Override
    public String sanitizeForCsv(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char firstChar = value.charAt(0);
        String result = value;
        if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
            result = "'" + value;
        } else {
            String trimmed = value.trim();
            if (!trimmed.isEmpty()) {
                char trimmedFirst = trimmed.charAt(0);
                if (trimmedFirst == '=' || trimmedFirst == '+' || trimmedFirst == '-' || trimmedFirst == '@') {
                    result = "'" + value;
                }
            }
        }
        return result.replace("\"", "\"\"");
    }

    private void recordAudit(Long actorId, String actorEmail, Long tenantId, String reportType, int rowsCount) {
        try {
            if (superAdminAuditLogService != null) {
                String details = String.format("Exported %s report containing %d rows", reportType, rowsCount);
                String metadata = String.format("{\"reportType\":\"%s\",\"rows\":%d,\"exportedAt\":\"%s\"}",
                        reportType, rowsCount, LocalDateTime.now());
                superAdminAuditLogService.logAction(
                        actorId, actorEmail, null, null,
                        "EXPORT_ANALYTICS_REPORT", details,
                        "ANALYTICS_REPORT", AuditSeverity.INFO, "SUCCESS", tenantId, metadata
                );
            }
        } catch (Exception e) {
            log.warn("Failed to write audit log for report export: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportApplicationsCsv(Long companyId, Long candidateUserId, LocalDate from, LocalDate to, Long actorId, String actorEmail) {
        LocalDate startDate = (from != null) ? from : LocalDate.of(2000, 1, 1);
        LocalDate endDate = (to != null) ? to : LocalDate.now();

        List<JobApplication> apps;
        if (companyId != null) {
            apps = jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(
                    companyId, startDate.atStartOfDay(), endDate.atTime(23, 59, 59)
            );
        } else if (candidateUserId != null) {
            apps = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateUserId);
        } else {
            apps = jobApplicationRepository.findAll();
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8);

        // Header
        writer.println("Application ID,Job Title,Company,Location,Employment Type,Status,Salary,Applied Date,Created At");

        for (JobApplication a : apps) {
            writer.printf("%d,\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",%s,%s,%s%n",
                    a.getId(),
                    sanitizeForCsv(a.getJobTitle()),
                    sanitizeForCsv(a.getCompanyName()),
                    sanitizeForCsv(a.getLocation()),
                    a.getEmploymentType() != null ? a.getEmploymentType().name() : "",
                    a.getStatus() != null ? a.getStatus().name() : "",
                    a.getSalary() != null ? a.getSalary().toString() : "",
                    a.getAppliedDate() != null ? a.getAppliedDate().toString() : "",
                    a.getCreatedAt() != null ? a.getCreatedAt().toString() : ""
            );
        }

        writer.flush();
        recordAudit(actorId, actorEmail, companyId, "APPLICATIONS_CSV", apps.size());
        return out.toByteArray();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCompanyRecruitmentCsv(Long companyId, LocalDate from, LocalDate to, Long actorId, String actorEmail) {
        RecruitmentOverviewMetricsDto overview = recruitmentAnalyticsService.getRecruitmentOverview(companyId, "custom", from, to);
        List<JobPosting> jobs = jobPostingRepository.findByCompanyId(companyId);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8);

        // Section 1: Overview Summary
        writer.println("RECRUITMENT OVERVIEW SUMMARY");
        writer.println("Metric,Value");
        writer.printf("Total Jobs Created,%d%n", overview.getTotalJobs());
        writer.printf("Active Jobs,%d%n", overview.getActiveJobs());
        writer.printf("Closed Jobs,%d%n", overview.getClosedJobs());
        writer.printf("Total Applications Received,%d%n", overview.getTotalApplications());
        writer.printf("Interviews Scheduled,%d%n", overview.getInterviewCount());
        writer.printf("Interviews Completed,%d%n", overview.getCompletedInterviewsCount());
        writer.printf("Offers Extended,%d%n", overview.getOfferCount());
        writer.printf("Hires Accepted,%d%n", overview.getHiredCount());
        writer.printf("Application to Interview Rate,%s%%%n", overview.getApplicationToInterviewRate());
        writer.printf("Interview to Offer Rate,%s%%%n", overview.getInterviewToOfferRate());
        writer.printf("Offer Acceptance Rate,%s%%%n", overview.getOfferAcceptanceRate());
        writer.printf("Overall Funnel Conversion Rate,%s%%%n", overview.getOverallConversionRate());
        writer.printf("Average Time to Interview (Days),%.1f%n", overview.getAverageTimeToInterviewDays());
        writer.printf("Average Time to Hire (Days),%.1f%n", overview.getAverageTimeToHireDays());
        writer.println();

        // Section 2: Job-Level Performance
        writer.println("JOB-LEVEL PERFORMANCE BREAKDOWN");
        writer.println("Job ID,Title,Department,Location,Status,Applications,Interviews,Offers,Hires,Conversion Rate");

        for (JobPosting j : jobs) {
            JobPerformanceMetricsDto jm = recruitmentAnalyticsService.getJobPerformance(companyId, j.getId());
            writer.printf("%d,\"%s\",\"%s\",\"%s\",\"%s\",%d,%d,%d,%d,%s%%%n",
                    jm.getJobId(),
                    sanitizeForCsv(jm.getJobTitle()),
                    sanitizeForCsv(jm.getDepartment()),
                    sanitizeForCsv(jm.getLocation()),
                    jm.getStatus(),
                    jm.getApplicationsCount(),
                    jm.getInterviewCount(),
                    jm.getOfferCount(),
                    jm.getHiredCount(),
                    jm.getConversionRate()
            );
        }

        writer.flush();
        recordAudit(actorId, actorEmail, companyId, "COMPANY_RECRUITMENT_CSV", jobs.size());
        return out.toByteArray();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportPlatformSummaryCsv(LocalDate from, LocalDate to, Long actorId, String actorEmail) {
        PlatformOverviewAnalyticsDto platform = recruitmentAnalyticsService.getPlatformOverview("custom", from, to);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8);

        writer.println("PLATFORM-WIDE ADMINISTRATIVE ANALYTICS SUMMARY");
        writer.println("Metric,Value");
        writer.printf("Total Registered Users,%d%n", platform.getTotalUsers());
        writer.printf("Active Users,%d%n", platform.getActiveUsers());
        writer.printf("Candidate Users,%d%n", platform.getCandidateCount());
        writer.printf("Recruiters and Company Admins,%d%n", platform.getRecruiterCount());
        writer.printf("Platform Administrators,%d%n", platform.getAdminCount());
        writer.printf("Total Registered Companies,%d%n", platform.getTotalCompanies());
        writer.printf("Verified Companies,%d%n", platform.getVerifiedCompanies());
        writer.printf("Pending Verification Companies,%d%n", platform.getPendingCompanies());
        writer.printf("Total Platform Job Postings,%d%n", platform.getTotalJobs());
        writer.printf("Active Platform Job Postings,%d%n", platform.getActiveJobs());
        writer.printf("Total Applications Processed,%d%n", platform.getTotalApplications());
        writer.printf("Total Interviews Conducted,%d%n", platform.getTotalInterviews());
        writer.printf("Total Settled Revenue (INR),%s%n", platform.getTotalSettledRevenueInr().toPlainString());
        writer.printf("Successful Payment Transactions,%d%n", platform.getSuccessfulPaymentsCount());
        writer.printf("Failed Payment Transactions,%d%n", platform.getFailedPaymentsCount());

        writer.println();
        writer.println("ACTIVE SUBSCRIPTIONS BY TIER");
        writer.println("Plan Tier,Active Accounts Count");
        if (platform.getSubscriptionDistribution() != null) {
            platform.getSubscriptionDistribution().forEach((plan, count) -> {
                writer.printf("\"%s\",%d%n", sanitizeForCsv(plan), count);
            });
        }

        writer.flush();
        recordAudit(actorId, actorEmail, null, "PLATFORM_SUMMARY_CSV", 1);
        return out.toByteArray();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCompanyUsageCsv(Long companyId, Long actorId, String actorEmail) {
        CompanyUsageMetricsDto usage = recruitmentAnalyticsService.getCompanyUsageMetrics(companyId);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8);

        writer.println("COMPANY SUBSCRIPTION USAGE & METERING REPORT");
        writer.println("Dimension,Value");
        writer.printf("Company ID,%d%n", usage.getCompanyId());
        writer.printf("Billing Account ID,%s%n", usage.getBillingAccountId() != null ? usage.getBillingAccountId().toString() : "N/A");
        writer.printf("Plan Name,\"%s\"%n", sanitizeForCsv(usage.getPlanName()));
        writer.printf("Plan Code,\"%s\"%n", sanitizeForCsv(usage.getPlanCode()));
        writer.printf("Billing Interval,\"%s\"%n", sanitizeForCsv(usage.getBillingInterval()));
        writer.printf("Active Jobs Posted,%d%n", usage.getActiveJobsCount());
        writer.printf("Active Jobs Plan Quota,%d%n", usage.getActiveJobsLimit());
        writer.printf("Remaining Job Quota,%d%n", usage.getActiveJobsRemaining());
        writer.printf("Quota Consumed Percentage,%s%%%n", usage.getActiveJobsPercentageConsumed().toPlainString());
        writer.printf("Total Applications Metered,%d%n", usage.getTotalApplicationsMetered());
        writer.printf("Total Interviews Metered,%d%n", usage.getTotalInterviewsMetered());

        writer.flush();
        recordAudit(actorId, actorEmail, companyId, "COMPANY_USAGE_CSV", 1);
        return out.toByteArray();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportJobsCsv(Long companyId, LocalDate from, LocalDate to, Long actorId, String actorEmail) {
        List<JobPosting> jobs = (companyId != null) ? jobPostingRepository.findByCompanyId(companyId) : jobPostingRepository.findAll();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8);

        writer.println("Job ID,Title,Department,Location,Employment Type,Status,Views,Saves,Applications,Interviews,Offers,Hires,Conversion Rate,Published At,Expires At");

        for (JobPosting j : jobs) {
            JobPerformanceMetricsDto metrics = recruitmentAnalyticsService.getJobPerformance(companyId, j.getId());
            writer.printf("%d,\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",%d,%d,%d,%d,%d,%d,%s%%,%s,%s%n",
                    j.getId(),
                    sanitizeForCsv(j.getTitle()),
                    sanitizeForCsv(j.getDepartment()),
                    sanitizeForCsv(j.getLocation()),
                    sanitizeForCsv(j.getEmploymentType()),
                    j.getStatus(),
                    j.getViewsCount() != null ? j.getViewsCount() : 0,
                    j.getSavedCount() != null ? j.getSavedCount() : 0,
                    metrics.getApplicationsCount(),
                    metrics.getInterviewCount(),
                    metrics.getOfferCount(),
                    metrics.getHiredCount(),
                    metrics.getConversionRate() != null ? metrics.getConversionRate().toPlainString() : "0.00",
                    j.getPublishedAt() != null ? j.getPublishedAt().toString() : "N/A",
                    j.getExpiresAt() != null ? j.getExpiresAt().toString() : "N/A"
            );
        }

        writer.flush();
        recordAudit(actorId, actorEmail, companyId, "JOBS_PERFORMANCE_CSV", jobs.size());
        return out.toByteArray();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportRecruiterWorkloadCsv(Long companyId, Long actorId, String actorEmail) {
        com.hyrrapp.modules.analytics.dto.RecruiterWorkloadOverviewDto workload =
                recruitmentAnalyticsService.getRecruiterWorkload(companyId, null, "30d", null, null);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8);

        writer.println("Recruiter ID,Name,Email,Assigned Jobs,Active Jobs,Assigned Applications,Pending Reviews,Interviews,Offers,Hires,Scheduled Interviews");

        if (workload.getRecruiters() != null) {
            for (com.hyrrapp.modules.analytics.dto.RecruiterWorkloadSummaryDto r : workload.getRecruiters()) {
                writer.printf("%d,\"%s\",\"%s\",%d,%d,%d,%d,%d,%d,%d,%d%n",
                        r.getRecruiterId(),
                        sanitizeForCsv(r.getRecruiterName()),
                        sanitizeForCsv(r.getRecruiterEmail()),
                        r.getAssignedJobsCount(),
                        r.getActiveJobsCount(),
                        r.getAssignedApplicationsCount(),
                        r.getPendingReviewCount(),
                        r.getInterviewCount(),
                        r.getOfferCount(),
                        r.getHiredCount(),
                        r.getScheduledInterviewsCount()
                );
            }
        }

        writer.flush();
        recordAudit(actorId, actorEmail, companyId, "RECRUITER_WORKLOAD_CSV", workload.getRecruiters() != null ? workload.getRecruiters().size() : 0);
        return out.toByteArray();
    }
}

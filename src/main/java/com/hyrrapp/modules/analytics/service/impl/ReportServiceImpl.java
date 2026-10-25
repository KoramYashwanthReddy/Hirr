package com.hyrrapp.modules.analytics.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.analytics.dto.*;
import com.hyrrapp.modules.analytics.repository.AnalyticsQueryRepository;
import com.hyrrapp.modules.analytics.service.AnalyticsService;
import com.hyrrapp.modules.analytics.service.ReportService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportServiceImpl implements ReportService {

    private final AnalyticsQueryRepository queryRepository;
    private final UserRepository userRepository;
    private final AnalyticsService analyticsService;

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    @Override
    @Transactional(readOnly = true)
    public MonthlyReportResponse getMonthlyReport(int year, int month, String userEmail) {
        User user = getUserByEmail(userEmail);
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        List<JobApplication> apps = queryRepository.findByUserIdAndAppliedDateBetween(user.getId(), start, end);

        long totalApps = apps.size();
        long interviews = 0, offers = 0, rejections = 0;

        for (JobApplication app : apps) {
            if (app.getStatus() == ApplicationStatus.INTERVIEW) interviews++;
            else if (app.getStatus() == ApplicationStatus.OFFER) offers++;
            else if (app.getStatus() == ApplicationStatus.REJECTED) rejections++;
        }

        List<CompanyAnalyticsResponse> companies = analyticsService.getCompanyAnalytics(userEmail, 5);
        List<JobTitleAnalyticsResponse> jobTitles = analyticsService.getJobTitleAnalytics(userEmail, 5);
        List<TrendPointResponse> dailyTrend = analyticsService.getApplicationTrend("30d", userEmail);

        return MonthlyReportResponse.builder()
                .year(year)
                .month(month)
                .periodLabel(ym.getMonth().name() + " " + year)
                .totalApplications(totalApps)
                .interviewsScheduled(interviews)
                .offersReceived(offers)
                .rejectionsReceived(rejections)
                .topCompanies(companies)
                .topJobTitles(jobTitles)
                .dailyTrend(dailyTrend)
                .generatedAt(Instant.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PerformanceReportResponse getPerformanceReport(AnalyticsFilterRequest filter, String userEmail) {
        User user = getUserByEmail(userEmail);
        LocalDate from = filter != null && filter.getFrom() != null ? filter.getFrom() : LocalDate.now().minusDays(30);
        LocalDate to = filter != null && filter.getTo() != null ? filter.getTo() : LocalDate.now();

        List<JobApplication> apps = queryRepository.findByUserIdAndAppliedDateBetween(user.getId(), from, to);

        long total = apps.size();
        long interviews = 0, offers = 0;

        for (JobApplication app : apps) {
            if (app.getStatus() == ApplicationStatus.INTERVIEW) interviews++;
            else if (app.getStatus() == ApplicationStatus.OFFER) offers++;
        }

        BigDecimal conversionRate = total > 0
                ? BigDecimal.valueOf(offers).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        List<StatusAnalyticsResponse> statusBreakdown = analyticsService.getStatusAnalytics(userEmail);
        List<CompanyAnalyticsResponse> companyBreakdown = analyticsService.getCompanyAnalytics(userEmail, 10);

        return PerformanceReportResponse.builder()
                .from(from)
                .to(to)
                .totalApplications(total)
                .interviewCount(interviews)
                .offerCount(offers)
                .overallConversionRate(conversionRate)
                .statusBreakdown(statusBreakdown)
                .companyBreakdown(companyBreakdown)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportApplicationsCsv(AnalyticsFilterRequest filter, String userEmail) {
        User user = getUserByEmail(userEmail);
        LocalDate from = filter != null && filter.getFrom() != null ? filter.getFrom() : LocalDate.of(2000, 1, 1);
        LocalDate to = filter != null && filter.getTo() != null ? filter.getTo() : LocalDate.now();

        List<JobApplication> apps = queryRepository.findByUserIdAndAppliedDateBetween(user.getId(), from, to);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(out);

        writer.println("Application ID,Company,Job Title,Location,Employment Type,Salary,Status,Applied Date,Created At");

        for (JobApplication app : apps) {
            writer.printf("%d,\"%s\",\"%s\",\"%s\",\"%s\",%s,\"%s\",%s,%s%n",
                    app.getId(),
                    escapeCsv(app.getCompanyName()),
                    escapeCsv(app.getJobTitle()),
                    escapeCsv(app.getLocation() != null ? app.getLocation() : ""),
                    app.getEmploymentType() != null ? app.getEmploymentType().name() : "",
                    app.getSalary() != null ? app.getSalary().toString() : "",
                    app.getStatus().name(),
                    app.getAppliedDate() != null ? app.getAppliedDate().toString() : "",
                    app.getCreatedAt() != null ? app.getCreatedAt().toString() : ""
            );
        }

        writer.flush();
        return out.toByteArray();
    }

    private String escapeCsv(String input) {
        if (input == null || input.isEmpty()) return "";
        char firstChar = input.charAt(0);
        String result = input;
        if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
            result = "'" + input;
        } else {
            String trimmed = input.trim();
            if (!trimmed.isEmpty()) {
                char trimmedFirst = trimmed.charAt(0);
                if (trimmedFirst == '=' || trimmedFirst == '+' || trimmedFirst == '-' || trimmedFirst == '@') {
                    result = "'" + input;
                }
            }
        }
        return result.replace("\"", "\"\"");
    }
}

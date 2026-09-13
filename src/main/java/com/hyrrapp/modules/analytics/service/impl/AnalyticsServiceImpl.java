package com.hyrrapp.modules.analytics.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.analytics.dto.*;
import com.hyrrapp.modules.analytics.repository.AnalyticsQueryRepository;
import com.hyrrapp.modules.analytics.service.AnalyticsService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.preference.service.UserPreferenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnalyticsServiceImpl implements AnalyticsService {

    private final AnalyticsQueryRepository queryRepository;
    private final UserRepository userRepository;
    private final UserPreferenceService preferenceService;

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private BigDecimal calcPercentage(long numerator, long denominator) {
        if (denominator == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional(readOnly = true)
    public AnalyticsOverviewResponse getOverview(String userEmail) {
        User user = getUserByEmail(userEmail);
        Long userId = user.getId();

        long totalApps = queryRepository.countByUserId(userId);
        long activeApps = queryRepository.countActiveByUserId(userId);
        long interviews = queryRepository.countInterviewsByUserId(userId);
        long offers = queryRepository.countByUserIdAndStatus(userId, ApplicationStatus.OFFER);
        long rejections = queryRepository.countByUserIdAndStatus(userId, ApplicationStatus.REJECTED);
        long withdrawals = queryRepository.countByUserIdAndStatus(userId, ApplicationStatus.WITHDRAWN);

        List<Object[]> interviewStatusList = queryRepository.findInterviewStatusDistributionByUserId(userId);
        long completedInterviews = 0;
        for (Object[] row : interviewStatusList) {
            if (InterviewStatus.COMPLETED.name().equals(row[0].toString())) {
                completedInterviews = (Long) row[1];
            }
        }

        BigDecimal responseRate = calcPercentage(totalApps - queryRepository.countByUserIdAndStatus(userId, ApplicationStatus.APPLIED), totalApps);
        BigDecimal interviewRate = calcPercentage(interviews, totalApps);
        BigDecimal offerRate = calcPercentage(offers, totalApps);
        BigDecimal rejectionRate = calcPercentage(rejections, totalApps);

        TimeToStageResponse timeMetrics = getTimeToStageMetrics(userEmail);

        return AnalyticsOverviewResponse.builder()
                .totalApplications(totalApps)
                .activeApplications(activeApps)
                .interviews(interviews)
                .completedInterviews(completedInterviews)
                .offers(offers)
                .rejections(rejections)
                .withdrawals(withdrawals)
                .applicationResponseRate(responseRate)
                .interviewRate(interviewRate)
                .offerRate(offerRate)
                .rejectionRate(rejectionRate)
                .averageTimeToInterviewDays(timeMetrics.getAverageTimeToInterviewDays())
                .averageTimeToOfferDays(timeMetrics.getAverageTimeToOfferDays())
                .averageApplicationsPerWeek(totalApps > 0 ? (double) totalApps / 4.0 : 0.0)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationFunnelResponse getFunnel(String userEmail) {
        User user = getUserByEmail(userEmail);
        long totalApps = queryRepository.countByUserId(user.getId());

        List<FunnelStageResponse> stages = new ArrayList<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            long count = queryRepository.countByUserIdAndStatus(user.getId(), status);
            stages.add(FunnelStageResponse.builder()
                    .status(status)
                    .count(count)
                    .percentage(calcPercentage(count, totalApps))
                    .build());
        }

        return ApplicationFunnelResponse.builder()
                .totalApplications(totalApps)
                .stages(stages)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ConversionRateResponse getConversionMetrics(String userEmail) {
        User user = getUserByEmail(userEmail);
        Long userId = user.getId();

        long totalApps = queryRepository.countByUserId(userId);
        long interviews = queryRepository.countInterviewsByUserId(userId);
        long offers = queryRepository.countByUserIdAndStatus(userId, ApplicationStatus.OFFER);
        long rejections = queryRepository.countByUserIdAndStatus(userId, ApplicationStatus.REJECTED);

        return ConversionRateResponse.builder()
                .appliedToInterviewRate(calcPercentage(interviews, totalApps))
                .interviewToOfferRate(calcPercentage(offers, interviews))
                .appliedToOfferRate(calcPercentage(offers, totalApps))
                .interviewToRejectionRate(calcPercentage(rejections, interviews))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrendPointResponse> getApplicationTrend(String period, String userEmail) {
        User user = getUserByEmail(userEmail);
        int days = switch (period != null ? period.toLowerCase() : "30d") {
            case "7d" -> 7;
            case "90d" -> 90;
            case "6m" -> 180;
            case "1y" -> 365;
            default -> 30;
        };

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(days - 1);

        List<JobApplication> apps = queryRepository.findByUserIdAndAppliedDateBetween(user.getId(), startDate, endDate);
        Map<String, Long> countMap = new LinkedHashMap<>();

        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            countMap.put(date.toString(), 0L);
        }

        for (JobApplication app : apps) {
            if (app.getAppliedDate() != null) {
                String key = app.getAppliedDate().toString();
                countMap.put(key, countMap.getOrDefault(key, 0L) + 1);
            }
        }

        List<TrendPointResponse> trend = new ArrayList<>();
        countMap.forEach((dateKey, count) -> trend.add(new TrendPointResponse(dateKey, count)));
        return trend;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StatusAnalyticsResponse> getStatusAnalytics(String userEmail) {
        User user = getUserByEmail(userEmail);
        long totalApps = queryRepository.countByUserId(user.getId());
        List<Object[]> rows = queryRepository.findStatusDistributionByUserId(user.getId());

        List<StatusAnalyticsResponse> result = new ArrayList<>();
        for (Object[] row : rows) {
            ApplicationStatus status = (ApplicationStatus) row[0];
            long count = (Long) row[1];
            result.add(StatusAnalyticsResponse.builder()
                    .status(status)
                    .count(count)
                    .percentage(calcPercentage(count, totalApps))
                    .build());
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyAnalyticsResponse> getCompanyAnalytics(String userEmail, Integer limit) {
        User user = getUserByEmail(userEmail);
        List<Object[]> rows = queryRepository.findCompanyAnalyticsByUserId(user.getId());

        int max = limit != null && limit > 0 ? Math.min(limit, 50) : 10;
        List<CompanyAnalyticsResponse> result = new ArrayList<>();

        for (int i = 0; i < Math.min(rows.size(), max); i++) {
            Object[] row = rows.get(i);
            String company = (String) row[0];
            long total = (Long) row[1];
            long interviews = row[2] != null ? ((Number) row[2]).longValue() : 0;
            long offers = row[3] != null ? ((Number) row[3]).longValue() : 0;
            long rejections = row[4] != null ? ((Number) row[4]).longValue() : 0;

            result.add(CompanyAnalyticsResponse.builder()
                    .companyName(company)
                    .applicationCount(total)
                    .interviewCount(interviews)
                    .offerCount(offers)
                    .rejectionCount(rejections)
                    .interviewRate(calcPercentage(interviews, total))
                    .offerRate(calcPercentage(offers, total))
                    .build());
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobTitleAnalyticsResponse> getJobTitleAnalytics(String userEmail, Integer limit) {
        User user = getUserByEmail(userEmail);
        List<Object[]> rows = queryRepository.findJobTitleAnalyticsByUserId(user.getId());
        int max = limit != null && limit > 0 ? Math.min(limit, 50) : 10;

        List<JobTitleAnalyticsResponse> result = new ArrayList<>();
        for (int i = 0; i < Math.min(rows.size(), max); i++) {
            Object[] row = rows.get(i);
            result.add(JobTitleAnalyticsResponse.builder()
                    .jobTitle((String) row[0])
                    .applicationCount((Long) row[1])
                    .interviewCount(row[2] != null ? ((Number) row[2]).longValue() : 0)
                    .offerCount(row[3] != null ? ((Number) row[3]).longValue() : 0)
                    .build());
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationAnalyticsResponse> getLocationAnalytics(String userEmail, Integer limit) {
        User user = getUserByEmail(userEmail);
        List<Object[]> rows = queryRepository.findLocationAnalyticsByUserId(user.getId());
        int max = limit != null && limit > 0 ? Math.min(limit, 50) : 10;

        List<LocationAnalyticsResponse> result = new ArrayList<>();
        for (int i = 0; i < Math.min(rows.size(), max); i++) {
            Object[] row = rows.get(i);
            result.add(LocationAnalyticsResponse.builder()
                    .location((String) row[0])
                    .applicationCount((Long) row[1])
                    .offerCount(row[2] != null ? ((Number) row[2]).longValue() : 0)
                    .build());
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmploymentTypeAnalyticsResponse> getEmploymentTypeAnalytics(String userEmail) {
        User user = getUserByEmail(userEmail);
        List<Object[]> rows = queryRepository.findEmploymentTypeAnalyticsByUserId(user.getId());

        List<EmploymentTypeAnalyticsResponse> result = new ArrayList<>();
        for (Object[] row : rows) {
            EmploymentType type = (EmploymentType) row[0];
            long count = (Long) row[1];
            long offers = row[2] != null ? ((Number) row[2]).longValue() : 0;

            result.add(EmploymentTypeAnalyticsResponse.builder()
                    .employmentType(type)
                    .applicationCount(count)
                    .offerCount(offers)
                    .offerRate(calcPercentage(offers, count))
                    .build());
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewAnalyticsSummaryResponse getInterviewAnalytics(String userEmail) {
        User user = getUserByEmail(userEmail);
        Long userId = user.getId();

        long total = queryRepository.countInterviewsByUserId(userId);
        List<Object[]> dist = queryRepository.findInterviewStatusDistributionByUserId(userId);

        long scheduled = 0, completed = 0, cancelled = 0, rescheduled = 0, noShow = 0;
        for (Object[] row : dist) {
            String statusStr = row[0].toString();
            long cnt = (Long) row[1];
            if (InterviewStatus.SCHEDULED.name().equals(statusStr)) scheduled = cnt;
            else if (InterviewStatus.COMPLETED.name().equals(statusStr)) completed = cnt;
            else if (InterviewStatus.CANCELLED.name().equals(statusStr)) cancelled = cnt;
            else if (InterviewStatus.RESCHEDULED.name().equals(statusStr)) rescheduled = cnt;
            else if (InterviewStatus.NO_SHOW.name().equals(statusStr)) noShow = cnt;
        }

        Double avgDuration = queryRepository.findAverageInterviewDurationByUserId(userId);

        return InterviewAnalyticsSummaryResponse.builder()
                .totalInterviews(total)
                .scheduledCount(scheduled)
                .completedCount(completed)
                .cancelledCount(cancelled)
                .rescheduledCount(rescheduled)
                .noShowCount(noShow)
                .completionRate(calcPercentage(completed, total))
                .cancellationRate(calcPercentage(cancelled, total))
                .noShowRate(calcPercentage(noShow, total))
                .averageDurationMinutes(avgDuration != null ? avgDuration : 0.0)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TimeToStageResponse getTimeToStageMetrics(String userEmail) {
        User user = getUserByEmail(userEmail);
        List<JobApplication> apps = queryRepository.findByUserIdAndAppliedDateBetween(user.getId(), LocalDate.of(2000, 1, 1), LocalDate.now().plusDays(1));

        double sumInterviewDays = 0, sumOfferDays = 0, sumRejectionDays = 0;
        int countInterview = 0, countOffer = 0, countRejection = 0;

        for (JobApplication app : apps) {
            if (app.getCreatedAt() != null) {
                LocalDate created = app.getCreatedAt().toLocalDate();
                if (app.getStatus() == ApplicationStatus.INTERVIEW && app.getAppliedDate() != null) {
                    sumInterviewDays += Math.max(0, ChronoUnit.DAYS.between(app.getAppliedDate(), created));
                    countInterview++;
                } else if (app.getStatus() == ApplicationStatus.OFFER && app.getAppliedDate() != null) {
                    sumOfferDays += Math.max(0, ChronoUnit.DAYS.between(app.getAppliedDate(), created));
                    countOffer++;
                } else if (app.getStatus() == ApplicationStatus.REJECTED && app.getAppliedDate() != null) {
                    sumRejectionDays += Math.max(0, ChronoUnit.DAYS.between(app.getAppliedDate(), created));
                    countRejection++;
                }
            }
        }

        return TimeToStageResponse.builder()
                .averageTimeToInterviewDays(countInterview > 0 ? sumInterviewDays / countInterview : 0.0)
                .averageTimeToOfferDays(countOffer > 0 ? sumOfferDays / countOffer : 0.0)
                .averageTimeToRejectionDays(countRejection > 0 ? sumRejectionDays / countRejection : 0.0)
                .build();
    }
}

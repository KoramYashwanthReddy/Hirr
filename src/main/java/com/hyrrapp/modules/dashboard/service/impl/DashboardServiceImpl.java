package com.hyrrapp.modules.dashboard.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.dashboard.dto.ActivitySummaryResponse;
import com.hyrrapp.modules.dashboard.dto.ApplicationAnalyticsResponse;
import com.hyrrapp.modules.dashboard.dto.ApplicationStatusCountResponse;
import com.hyrrapp.modules.dashboard.dto.ApplicationTrendResponse;
import com.hyrrapp.modules.dashboard.dto.ConversionAnalyticsResponse;
import com.hyrrapp.modules.dashboard.dto.DashboardOverviewResponse;
import com.hyrrapp.modules.dashboard.dto.DashboardSummaryResponse;
import com.hyrrapp.modules.dashboard.dto.InterviewAnalyticsResponse;
import com.hyrrapp.modules.dashboard.dto.InterviewStatusCountResponse;
import com.hyrrapp.modules.dashboard.dto.RecentActivityResponse;
import com.hyrrapp.modules.dashboard.dto.UpcomingInterviewResponse;
import com.hyrrapp.modules.dashboard.projection.ApplicationStatusCountProjection;
import com.hyrrapp.modules.dashboard.projection.InterviewStatusCountProjection;
import com.hyrrapp.modules.dashboard.service.DashboardService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private static final Set<ApplicationStatus> ACTIVE_APPLICATION_STATUSES = Set.of(
            ApplicationStatus.APPLIED,
            ApplicationStatus.SCREENING,
            ApplicationStatus.INTERVIEW,
            ApplicationStatus.OFFER
    );

    private static final Set<ApplicationStatus> CLOSED_APPLICATION_STATUSES = Set.of(
            ApplicationStatus.REJECTED,
            ApplicationStatus.WITHDRAWN
    );

    private static final Set<InterviewStatus> UPCOMING_INTERVIEW_STATUSES = Set.of(
            InterviewStatus.SCHEDULED,
            InterviewStatus.RESCHEDULED
    );

    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationStatusHistoryRepository applicationStatusHistoryRepository;
    private final InterviewRepository interviewRepository;
    private final InterviewStatusHistoryRepository interviewStatusHistoryRepository;
    private final UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.service.ProfileCompletionService profileCompletionService;

    @Override
    @Transactional(readOnly = true)
    @org.springframework.cache.annotation.Cacheable(value = "hirr_dashboard", key = "'summary:' + #userEmail")
    public DashboardSummaryResponse getDashboardSummary(String userEmail) {
        User user = findUserByEmail(userEmail);
        Long userId = user.getId();

        long totalApps = jobApplicationRepository.countByUserId(userId);
        long activeApps = jobApplicationRepository.countByUserIdAndStatusIn(userId, ACTIVE_APPLICATION_STATUSES);
        long closedApps = jobApplicationRepository.countByUserIdAndStatusIn(userId, CLOSED_APPLICATION_STATUSES);
        long offers = jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.OFFER);
        long rejections = jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.REJECTED);

        long totalInterviews = interviewRepository.countByApplicationUserId(userId);
        long upcomingInterviews = interviewRepository.countByApplicationUserIdAndStatusInAndScheduledAtAfter(
                userId, UPCOMING_INTERVIEW_STATUSES, LocalDateTime.now()
        );
        long completedInterviews = interviewRepository.countByApplicationUserIdAndStatus(userId, InterviewStatus.COMPLETED);
        long cancelledInterviews = interviewRepository.countByApplicationUserIdAndStatus(userId, InterviewStatus.CANCELLED);
        long rescheduledInterviews = interviewRepository.countByApplicationUserIdAndStatus(userId, InterviewStatus.RESCHEDULED);
        long noShowInterviews = interviewRepository.countByApplicationUserIdAndStatus(userId, InterviewStatus.NO_SHOW);

        int profileScore = 0;
        List<String> incompleteSections = List.of();
        if (profileCompletionService != null) {
            try {
                var comp = profileCompletionService.calculateProfileCompletion(userId);
                if (comp != null) {
                    profileScore = comp.getTotalPercentage();
                    incompleteSections = comp.getMissingSections() != null
                            ? comp.getMissingSections().stream()
                                    .map(com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse.MissingSection::getTitle)
                                    .collect(Collectors.toList())
                            : List.of();
                }
            } catch (Exception e) {
                log.warn("Error calculating profile completion for dashboard user {}: {}", userId, e.getMessage());
            }
        }

        return DashboardSummaryResponse.builder()
                .totalApplications(totalApps)
                .activeApplications(activeApps)
                .closedApplications(closedApps)
                .interviews(totalInterviews)
                .upcomingInterviews(upcomingInterviews)
                .completedInterviews(completedInterviews)
                .cancelledInterviews(cancelledInterviews)
                .rescheduledInterviews(rescheduledInterviews)
                .noShowInterviews(noShowInterviews)
                .offers(offers)
                .rejections(rejections)
                .profileScore(profileScore)
                .profileCompletionPercentage(profileScore)
                .incompleteSections(incompleteSections)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationAnalyticsResponse getApplicationAnalytics(String userEmail) {
        User user = findUserByEmail(userEmail);
        Long userId = user.getId();

        long totalApps = jobApplicationRepository.countByUserId(userId);
        long activeApps = jobApplicationRepository.countByUserIdAndStatusIn(userId, ACTIVE_APPLICATION_STATUSES);
        long closedApps = jobApplicationRepository.countByUserIdAndStatusIn(userId, CLOSED_APPLICATION_STATUSES);

        List<ApplicationStatusCountProjection> projections = jobApplicationRepository.countApplicationsByStatusGrouped(userId);
        Map<ApplicationStatus, Long> distribution = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            distribution.put(status, 0L);
        }
        for (ApplicationStatusCountProjection proj : projections) {
            distribution.put(proj.getStatus(), proj.getCount());
        }

        long last7Days = jobApplicationRepository.countByUserIdAndCreatedAtAfter(userId, LocalDateTime.now().minusDays(7));
        long last30Days = jobApplicationRepository.countByUserIdAndCreatedAtAfter(userId, LocalDateTime.now().minusDays(30));

        return ApplicationAnalyticsResponse.builder()
                .totalApplications(totalApps)
                .activeApplications(activeApps)
                .closedApplications(closedApps)
                .statusDistribution(distribution)
                .applicationsLast7Days(last7Days)
                .applicationsLast30Days(last30Days)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationStatusCountResponse> getApplicationStatusDistribution(String userEmail) {
        User user = findUserByEmail(userEmail);
        List<ApplicationStatusCountProjection> projections = jobApplicationRepository.countApplicationsByStatusGrouped(user.getId());
        return projections.stream()
                .map(p -> new ApplicationStatusCountResponse(p.getStatus(), p.getCount()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationTrendResponse> getApplicationTrend(String period, String userEmail) {
        User user = findUserByEmail(userEmail);
        int days = resolveDaysForPeriod(period);

        LocalDateTime since = LocalDateTime.now().minusDays(days).withHour(0).withMinute(0).withSecond(0).withNano(0);
        List<LocalDateTime> timestamps = jobApplicationRepository.findApplicationCreationTimestampsSince(user.getId(), since);

        Map<LocalDate, Long> countByDate = timestamps.stream()
                .collect(Collectors.groupingBy(LocalDateTime::toLocalDate, Collectors.counting()));

        LocalDate start = since.toLocalDate();
        LocalDate end = LocalDate.now();

        List<ApplicationTrendResponse> trend = new ArrayList<>();
        LocalDate current = start;
        while (!current.isAfter(end)) {
            trend.add(new ApplicationTrendResponse(current, countByDate.getOrDefault(current, 0L)));
            current = current.plusDays(1);
        }

        return trend;
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewAnalyticsResponse getInterviewAnalytics(String userEmail) {
        User user = findUserByEmail(userEmail);
        Long userId = user.getId();

        long totalInterviews = interviewRepository.countByApplicationUserId(userId);
        long upcomingInterviews = interviewRepository.countByApplicationUserIdAndStatusInAndScheduledAtAfter(
                userId, UPCOMING_INTERVIEW_STATUSES, LocalDateTime.now()
        );
        long completedInterviews = interviewRepository.countByApplicationUserIdAndStatus(userId, InterviewStatus.COMPLETED);
        long cancelledInterviews = interviewRepository.countByApplicationUserIdAndStatus(userId, InterviewStatus.CANCELLED);
        long rescheduledInterviews = interviewRepository.countByApplicationUserIdAndStatus(userId, InterviewStatus.RESCHEDULED);
        long noShowInterviews = interviewRepository.countByApplicationUserIdAndStatus(userId, InterviewStatus.NO_SHOW);

        List<InterviewStatusCountProjection> projections = interviewRepository.countInterviewsByStatusGrouped(userId);
        Map<InterviewStatus, Long> distribution = new EnumMap<>(InterviewStatus.class);
        for (InterviewStatus status : InterviewStatus.values()) {
            distribution.put(status, 0L);
        }
        for (InterviewStatusCountProjection proj : projections) {
            distribution.put(proj.getStatus(), proj.getCount());
        }

        return InterviewAnalyticsResponse.builder()
                .totalInterviews(totalInterviews)
                .upcomingInterviews(upcomingInterviews)
                .completedInterviews(completedInterviews)
                .cancelledInterviews(cancelledInterviews)
                .rescheduledInterviews(rescheduledInterviews)
                .noShowInterviews(noShowInterviews)
                .statusDistribution(distribution)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewStatusCountResponse> getInterviewStatusDistribution(String userEmail) {
        User user = findUserByEmail(userEmail);
        List<InterviewStatusCountProjection> projections = interviewRepository.countInterviewsByStatusGrouped(user.getId());
        return projections.stream()
                .map(p -> new InterviewStatusCountResponse(p.getStatus(), p.getCount()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UpcomingInterviewResponse> getUpcomingInterviews(Integer limit, String userEmail) {
        User user = findUserByEmail(userEmail);
        int parsedLimit = validateLimit(limit, 5, 1, 20);

        List<Interview> interviews = interviewRepository.findUpcomingInterviews(
                user.getId(), UPCOMING_INTERVIEW_STATUSES, LocalDateTime.now(), PageRequest.of(0, parsedLimit)
        );

        return interviews.stream()
                .map(UpcomingInterviewResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecentActivityResponse> getRecentActivity(Integer limit, String userEmail) {
        User user = findUserByEmail(userEmail);
        int parsedLimit = validateLimit(limit, 10, 1, 50);

        List<RecentActivityResponse> activities = new ArrayList<>();

        // 1. Recent application creations
        List<JobApplication> recentApps = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(
                user.getId(), PageRequest.of(0, parsedLimit)
        );
        for (JobApplication app : recentApps) {
            activities.add(RecentActivityResponse.builder()
                    .type("APPLICATION_CREATED")
                    .applicationId(app.getId())
                    .description("Created application for " + app.getJobTitle() + " at " + app.getCompanyName())
                    .timestamp(app.getCreatedAt())
                    .build());
        }

        // 2. Recent application status changes
        List<ApplicationStatusHistory> appHistory = applicationStatusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(
                user.getId(), PageRequest.of(0, parsedLimit)
        );
        for (ApplicationStatusHistory h : appHistory) {
            if (h.getPreviousStatus() != null) { // exclude initial creation status log to avoid duplicate
                activities.add(RecentActivityResponse.builder()
                        .type("APPLICATION_STATUS_CHANGED")
                        .applicationId(h.getApplication() != null ? h.getApplication().getId() : null)
                        .description("Application moved from " + h.getPreviousStatus() + " to " + h.getNewStatus())
                        .timestamp(h.getChangedAt())
                        .build());
            }
        }

        // 3. Recent interview scheduling / changes
        List<InterviewStatusHistory> interviewHistory = interviewStatusHistoryRepository.findByInterviewApplicationUserIdOrderByChangedAtDesc(
                user.getId(), PageRequest.of(0, parsedLimit)
        );
        for (InterviewStatusHistory h : interviewHistory) {
            String type = h.getPreviousStatus() == null ? "INTERVIEW_SCHEDULED" : "INTERVIEW_STATUS_CHANGED";
            String desc = h.getPreviousStatus() == null
                    ? "Scheduled " + (h.getInterview() != null ? h.getInterview().getRound() : "") + " interview"
                    : "Interview status changed from " + h.getPreviousStatus() + " to " + h.getNewStatus();
            activities.add(RecentActivityResponse.builder()
                    .type(type)
                    .interviewId(h.getInterview() != null ? h.getInterview().getId() : null)
                    .applicationId(h.getInterview() != null && h.getInterview().getApplication() != null
                            ? h.getInterview().getApplication().getId() : null)
                    .description(desc)
                    .timestamp(h.getChangedAt())
                    .build());
        }

        return activities.stream()
                .sorted(Comparator.comparing(RecentActivityResponse::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(parsedLimit)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ConversionAnalyticsResponse getConversionMetrics(String userEmail) {
        User user = findUserByEmail(userEmail);
        Long userId = user.getId();

        long totalApps = jobApplicationRepository.countByUserId(userId);
        long screeningApps = jobApplicationRepository.countByUserIdAndStatusIn(
                userId, Set.of(ApplicationStatus.SCREENING, ApplicationStatus.INTERVIEW, ApplicationStatus.OFFER)
        );
        long interviewApps = jobApplicationRepository.countByUserIdAndStatusIn(
                userId, Set.of(ApplicationStatus.INTERVIEW, ApplicationStatus.OFFER)
        );
        long offers = jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.OFFER);
        long rejections = jobApplicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.REJECTED);

        BigDecimal interviewRate;
        BigDecimal offerRate;

        if (totalApps == 0) {
            interviewRate = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            offerRate = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            interviewRate = BigDecimal.valueOf((double) interviewApps / totalApps * 100).setScale(2, RoundingMode.HALF_UP);
            offerRate = BigDecimal.valueOf((double) offers / totalApps * 100).setScale(2, RoundingMode.HALF_UP);
        }

        return ConversionAnalyticsResponse.builder()
                .totalApplications(totalApps)
                .screeningApplications(screeningApps)
                .interviewApplications(interviewApps)
                .offers(offers)
                .rejections(rejections)
                .interviewRate(interviewRate)
                .offerRate(offerRate)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ActivitySummaryResponse getActivitySummary(String userEmail) {
        User user = findUserByEmail(userEmail);
        Long userId = user.getId();

        LocalDateTime minus7Days = LocalDateTime.now().minusDays(7);
        LocalDateTime minus30Days = LocalDateTime.now().minusDays(30);

        long app7 = jobApplicationRepository.countByUserIdAndCreatedAtAfter(userId, minus7Days);
        long app30 = jobApplicationRepository.countByUserIdAndCreatedAtAfter(userId, minus30Days);

        long int7 = interviewRepository.countByApplicationUserIdAndCreatedAtAfter(userId, minus7Days);
        long int30 = interviewRepository.countByApplicationUserIdAndCreatedAtAfter(userId, minus30Days);

        return ActivitySummaryResponse.builder()
                .applicationsLast7Days(app7)
                .applicationsLast30Days(app30)
                .interviewsLast7Days(int7)
                .interviewsLast30Days(int30)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    @org.springframework.cache.annotation.Cacheable(value = "hirr_dashboard", key = "'overview:' + #userEmail")
    public DashboardOverviewResponse getDashboardOverview(String userEmail) {
        return DashboardOverviewResponse.builder()
                .summary(getDashboardSummary(userEmail))
                .applications(getApplicationAnalytics(userEmail))
                .interviews(getInterviewAnalytics(userEmail))
                .conversion(getConversionMetrics(userEmail))
                .upcomingInterviews(getUpcomingInterviews(5, userEmail))
                .recentActivity(getRecentActivity(10, userEmail))
                .build();
    }

    private User findUserByEmail(String email) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }

    private int resolveDaysForPeriod(String period) {
        if (period == null || period.isBlank()) {
            return 30; // default 30d
        }
        return switch (period.trim().toLowerCase()) {
            case "7d" -> 7;
            case "30d" -> 30;
            case "90d" -> 90;
            case "1y" -> 365;
            default -> throw new BadRequestException("Invalid period: '" + period + "'. Supported periods are: 7d, 30d, 90d, 1y");
        };
    }

    private int validateLimit(Integer limit, int defaultValue, int min, int max) {
        if (limit == null) {
            return defaultValue;
        }
        if (limit < min || limit > max) {
            throw new BadRequestException("Limit must be between " + min + " and " + max + ". Provided: " + limit);
        }
        return limit;
    }
}

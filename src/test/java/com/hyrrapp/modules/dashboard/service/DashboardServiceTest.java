package com.hyrrapp.modules.dashboard.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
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
import com.hyrrapp.modules.dashboard.service.impl.DashboardServiceImpl;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ApplicationStatusHistoryRepository applicationStatusHistoryRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .name("Jane Doe")
                .email("jane.doe@example.com")
                .role(Role.USER)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Zero-data user should receive 0 counts and 0.00% rates without errors")
    void testZeroDataUser() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.countByUserId(1L)).thenReturn(0L);

        ConversionAnalyticsResponse conversion = dashboardService.getConversionMetrics("jane.doe@example.com");
        assertThat(conversion.getTotalApplications()).isEqualTo(0);
        assertThat(conversion.getInterviewRate()).isEqualTo(new BigDecimal("0.00"));
        assertThat(conversion.getOfferRate()).isEqualTo(new BigDecimal("0.00"));

        DashboardSummaryResponse summary = dashboardService.getDashboardSummary("jane.doe@example.com");
        assertThat(summary.getTotalApplications()).isEqualTo(0);
        assertThat(summary.getInterviews()).isEqualTo(0);
    }

    @Test
    @DisplayName("Should retrieve correct dashboard summary counts")
    void testGetDashboardSummary() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.countByUserId(1L)).thenReturn(10L);
        when(jobApplicationRepository.countByUserIdAndStatusIn(eq(1L), anyCollection())).thenReturn(7L);
        when(jobApplicationRepository.countByUserIdAndStatus(1L, ApplicationStatus.OFFER)).thenReturn(2L);
        when(jobApplicationRepository.countByUserIdAndStatus(1L, ApplicationStatus.REJECTED)).thenReturn(3L);

        when(interviewRepository.countByApplicationUserId(1L)).thenReturn(4L);
        when(interviewRepository.countByApplicationUserIdAndStatusInAndScheduledAtAfter(eq(1L), anyCollection(), any(LocalDateTime.class))).thenReturn(2L);
        when(interviewRepository.countByApplicationUserIdAndStatus(1L, InterviewStatus.COMPLETED)).thenReturn(1L);
        when(interviewRepository.countByApplicationUserIdAndStatus(1L, InterviewStatus.CANCELLED)).thenReturn(1L);

        DashboardSummaryResponse summary = dashboardService.getDashboardSummary("jane.doe@example.com");

        assertThat(summary.getTotalApplications()).isEqualTo(10L);
        assertThat(summary.getOffers()).isEqualTo(2L);
        assertThat(summary.getRejections()).isEqualTo(3L);
        assertThat(summary.getInterviews()).isEqualTo(4L);
        assertThat(summary.getUpcomingInterviews()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Should retrieve application analytics with status distribution and recent counts")
    void testGetApplicationAnalytics() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.countByUserId(1L)).thenReturn(5L);
        when(jobApplicationRepository.countByUserIdAndStatusIn(eq(1L), anyCollection())).thenReturn(4L);
        when(jobApplicationRepository.countApplicationsByStatusGrouped(1L)).thenReturn(List.of(
                new ApplicationStatusCountProjection() {
                    @Override public ApplicationStatus getStatus() { return ApplicationStatus.APPLIED; }
                    @Override public Long getCount() { return 3L; }
                },
                new ApplicationStatusCountProjection() {
                    @Override public ApplicationStatus getStatus() { return ApplicationStatus.INTERVIEW; }
                    @Override public Long getCount() { return 2L; }
                }
        ));
        when(jobApplicationRepository.countByUserIdAndCreatedAtAfter(eq(1L), any(LocalDateTime.class))).thenReturn(2L);

        ApplicationAnalyticsResponse analytics = dashboardService.getApplicationAnalytics("jane.doe@example.com");

        assertThat(analytics.getTotalApplications()).isEqualTo(5L);
        assertThat(analytics.getStatusDistribution().get(ApplicationStatus.APPLIED)).isEqualTo(3L);
        assertThat(analytics.getStatusDistribution().get(ApplicationStatus.INTERVIEW)).isEqualTo(2L);
        assertThat(analytics.getStatusDistribution().get(ApplicationStatus.OFFER)).isEqualTo(0L);
        assertThat(analytics.getApplicationsLast7Days()).isEqualTo(2L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"7d", "30d", "90d", "1y"})
    @DisplayName("Should generate application trend for valid period parameters")
    void testGetApplicationTrendValidPeriods(String period) {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findApplicationCreationTimestampsSince(eq(1L), any(LocalDateTime.class)))
                .thenReturn(List.of(LocalDateTime.now().minusDays(1), LocalDateTime.now()));

        List<ApplicationTrendResponse> trend = dashboardService.getApplicationTrend(period, "jane.doe@example.com");

        assertThat(trend).isNotEmpty();
    }

    @Test
    @DisplayName("Should reject invalid period parameter with 400 Bad Request")
    void testGetApplicationTrendInvalidPeriod() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> dashboardService.getApplicationTrend("10d", "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid period: '10d'");
    }

    @Test
    @DisplayName("Should compute conversion metrics with precise percentage calculations")
    void testGetConversionMetrics() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.countByUserId(1L)).thenReturn(20L);
        when(jobApplicationRepository.countByUserIdAndStatusIn(eq(1L), anyCollection()))
                .thenReturn(8L)  // screening
                .thenReturn(6L);  // interview
        when(jobApplicationRepository.countByUserIdAndStatus(1L, ApplicationStatus.OFFER)).thenReturn(2L);
        when(jobApplicationRepository.countByUserIdAndStatus(1L, ApplicationStatus.REJECTED)).thenReturn(5L);

        ConversionAnalyticsResponse conversion = dashboardService.getConversionMetrics("jane.doe@example.com");

        assertThat(conversion.getTotalApplications()).isEqualTo(20L);
        // interviewRate = (6 / 20) * 100 = 30.00%
        assertThat(conversion.getInterviewRate()).isEqualTo(new BigDecimal("30.00"));
        // offerRate = (2 / 20) * 100 = 10.00%
        assertThat(conversion.getOfferRate()).isEqualTo(new BigDecimal("10.00"));
    }

    @Test
    @DisplayName("Should retrieve upcoming interviews safely with valid limit")
    void testGetUpcomingInterviews() {
        JobApplication app = JobApplication.builder().id(10L).companyName("Google").jobTitle("SDE").build();
        Interview interview = Interview.builder()
                .id(100L)
                .application(app)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .meetingLink("https://meet.google.com/abc")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findUpcomingInterviews(eq(1L), anyCollection(), any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(List.of(interview));

        List<UpcomingInterviewResponse> result = dashboardService.getUpcomingInterviews(5, "jane.doe@example.com");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCompanyName()).isEqualTo("Google");
        assertThat(result.get(0).getRound()).isEqualTo(InterviewRound.TECHNICAL);
    }

    @Test
    @DisplayName("Should validate upcoming interview limit (reject < 1 or > 20)")
    void testUpcomingInterviewLimitValidation() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> dashboardService.getUpcomingInterviews(0, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Limit must be between 1 and 20");

        assertThatThrownBy(() -> dashboardService.getUpcomingInterviews(25, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Limit must be between 1 and 20");
    }

    @Test
    @DisplayName("Should merge and sort recent activities chronologically descending")
    void testGetRecentActivity() {
        JobApplication app = JobApplication.builder()
                .id(10L)
                .companyName("Meta")
                .jobTitle("Engineer")
                .createdAt(LocalDateTime.now().minusHours(5))
                .build();

        ApplicationStatusHistory appHist = ApplicationStatusHistory.builder()
                .id(1L)
                .application(app)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(LocalDateTime.now().minusHours(2))
                .build();

        Interview interview = Interview.builder().id(20L).application(app).round(InterviewRound.TECHNICAL).build();
        InterviewStatusHistory intHist = InterviewStatusHistory.builder()
                .id(2L)
                .interview(interview)
                .previousStatus(null)
                .newStatus(InterviewStatus.SCHEDULED)
                .changedAt(LocalDateTime.now().minusHours(1))
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(eq(1L), any(Pageable.class))).thenReturn(List.of(app));
        when(applicationStatusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(eq(1L), any(Pageable.class))).thenReturn(List.of(appHist));
        when(interviewStatusHistoryRepository.findByInterviewApplicationUserIdOrderByChangedAtDesc(eq(1L), any(Pageable.class))).thenReturn(List.of(intHist));

        List<RecentActivityResponse> activities = dashboardService.getRecentActivity(10, "jane.doe@example.com");

        assertThat(activities).hasSize(3);
        // Most recent first: intHist (-1h), then appHist (-2h), then app creation (-5h)
        assertThat(activities.get(0).getType()).isEqualTo("INTERVIEW_SCHEDULED");
        assertThat(activities.get(1).getType()).isEqualTo("APPLICATION_STATUS_CHANGED");
        assertThat(activities.get(2).getType()).isEqualTo("APPLICATION_CREATED");
    }
}

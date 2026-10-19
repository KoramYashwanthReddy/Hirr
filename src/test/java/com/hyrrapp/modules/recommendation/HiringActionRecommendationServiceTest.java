package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recommendation.dto.HiringActionOverviewDto;
import com.hyrrapp.modules.recommendation.dto.HiringActionRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CreateRecruiterTaskRequest;
import com.hyrrapp.modules.recommendation.dto.request.HiringActionFilterRequest;
import com.hyrrapp.modules.recommendation.entity.RecruiterTask;
import com.hyrrapp.modules.recommendation.enums.HiringActionCategory;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.HiringActionStatus;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.RecruiterTaskRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.impl.HiringActionRecommendationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HiringActionRecommendationServiceTest {

    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private InterviewEvaluationRepository interviewEvaluationRepository;
    @Mock
    private RecruiterTaskRepository recruiterTaskRepository;
    @Mock
    private RecommendationFeedbackRepository feedbackRepository;
    @Mock
    private CacheService cacheService;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @InjectMocks
    private HiringActionRecommendationServiceImpl service;

    private UserPrincipal recruiterPrincipal;
    private User recruiterUser;
    private Company company;
    private CompanyMember companyMember;

    @BeforeEach
    void setUp() {
        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .authorities(Collections.emptyList())
                .build();

        recruiterUser = User.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .name("Alex Recruiter")
                .role(Role.RECRUITER)
                .build();

        company = Company.builder()
                .id(10L)
                .name("Acme Corp")
                .build();

        companyMember = CompanyMember.builder()
                .id(1L)
                .user(recruiterUser)
                .company(company)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyMemberRepository.findByUserId(100L)).thenReturn(List.of(companyMember));
        when(userRepository.findById(100L)).thenReturn(Optional.of(recruiterUser));
        when(redisKeyService.getHiringActionsKey(any(), any(), anyInt(), anyInt(), any())).thenReturn("test:act:key");
        when(redisKeyService.getHiringActionOverviewKey(any(), any())).thenReturn("test:act:ovw:key");
        when(cacheService.get(any(), any())).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("Should detect unreviewed application waiting > 5 days as CRITICAL priority")
    void testDetectCriticalApplicationReview() {
        User candidate = User.builder().id(201L).name("Rahul Kumar").email("rahul@test.com").build();
        JobApplication app = JobApplication.builder()
                .id(501L)
                .user(candidate)
                .companyName("Acme Corp")
                .jobTitle("Senior Java Engineer")
                .status(ApplicationStatus.APPLIED)
                .createdAt(LocalDateTime.now().minusDays(6))
                .build();

        when(jobApplicationRepository.findByCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(app)));
        when(interviewRepository.findByApplicationCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());
        when(recruiterTaskRepository.findByCompanyIdAndStatusIn(eq(10L), any())).thenReturn(Collections.emptyList());

        PageResponse<HiringActionRecommendationDto> response = service.getRecommendedHiringActions(
                recruiterPrincipal, HiringActionFilterRequest.builder().build());

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        HiringActionRecommendationDto action = response.getContent().get(0);

        assertThat(action.getActionCategory()).isEqualTo(HiringActionCategory.APPLICATION_REVIEW);
        assertThat(action.getPriority()).isEqualTo(HiringActionPriority.CRITICAL);
        assertThat(action.getScoreType()).isEqualTo("ACTION_PRIORITY");
        assertThat(action.getMatchScore()).isGreaterThanOrEqualTo(90);
        assertThat(action.getCandidateName()).isEqualTo("Rahul Kumar");
        assertThat(action.getExplanation()).contains("6 days ago");
        assertThat(action.getDeepLinkUrl()).contains("501");
    }

    @Test
    @DisplayName("Should detect completed interview with overdue evaluation as CRITICAL priority")
    void testDetectOverdueInterviewFeedback() {
        User candidate = User.builder().id(202L).name("Priya Sharma").build();
        JobApplication app = JobApplication.builder()
                .id(502L)
                .user(candidate)
                .companyName("Acme Corp")
                .jobTitle("Cloud Architect")
                .status(ApplicationStatus.INTERVIEW)
                .createdAt(LocalDateTime.now().minusDays(10))
                .build();

        Interview interview = Interview.builder()
                .id(701L)
                .application(app)
                .round(InterviewRound.TECHNICAL)
                .status(InterviewStatus.COMPLETED)
                .scheduledAt(LocalDateTime.now().minusHours(50))
                .durationMinutes(60)
                .build();

        when(jobApplicationRepository.findByCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(app)));
        when(interviewRepository.findByApplicationCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(interview)));
        when(interviewEvaluationRepository.findByInterviewId(701L)).thenReturn(Collections.emptyList());
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());
        when(recruiterTaskRepository.findByCompanyIdAndStatusIn(eq(10L), any())).thenReturn(Collections.emptyList());

        PageResponse<HiringActionRecommendationDto> response = service.getRecommendedHiringActions(
                recruiterPrincipal, HiringActionFilterRequest.builder().build());

        assertThat(response.getContent()).isNotEmpty();
        HiringActionRecommendationDto feedbackAction = response.getContent().stream()
                .filter(a -> a.getActionCategory() == HiringActionCategory.INTERVIEW_FEEDBACK)
                .findFirst()
                .orElse(null);

        assertThat(feedbackAction).isNotNull();
        assertThat(feedbackAction.getPriority()).isEqualTo(HiringActionPriority.CRITICAL);
        assertThat(feedbackAction.getScoreType()).isEqualTo("ACTION_PRIORITY");
        assertThat(feedbackAction.getCandidateName()).isEqualTo("Priya Sharma");
        assertThat(feedbackAction.getExplanation()).contains("Evaluation scorecard has not been submitted");
        assertThat(feedbackAction.getDeepLinkUrl()).contains("701");
    }

    @Test
    @DisplayName("Should detect candidate in INTERVIEW stage requiring interview scheduling")
    void testDetectInterviewSchedulingNeeded() {
        User candidate = User.builder().id(203L).name("Amit Patel").build();
        JobApplication app = JobApplication.builder()
                .id(503L)
                .user(candidate)
                .companyName("Acme Corp")
                .jobTitle("Frontend Lead")
                .status(ApplicationStatus.INTERVIEW)
                .createdAt(LocalDateTime.now().minusDays(2))
                .build();

        when(jobApplicationRepository.findByCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(app)));
        when(interviewRepository.findByApplicationCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());
        when(recruiterTaskRepository.findByCompanyIdAndStatusIn(eq(10L), any())).thenReturn(Collections.emptyList());

        PageResponse<HiringActionRecommendationDto> response = service.getRecommendedHiringActions(
                recruiterPrincipal, HiringActionFilterRequest.builder().build());

        HiringActionRecommendationDto schedAction = response.getContent().stream()
                .filter(a -> a.getActionCategory() == HiringActionCategory.INTERVIEW_SCHEDULING)
                .findFirst()
                .orElse(null);

        assertThat(schedAction).isNotNull();
        assertThat(schedAction.getPriority()).isEqualTo(HiringActionPriority.HIGH);
        assertThat(schedAction.getTitle()).contains("Schedule interview");
        assertThat(schedAction.getDeepLinkUrl()).contains("interview-scheduling.html?applicationId=503");
    }

    @Test
    @DisplayName("Should suppress actions dismissed by recruiter feedback")
    void testSuppressDismissedAction() {
        User candidate = User.builder().id(204L).name("Vikram Singh").build();
        JobApplication app = JobApplication.builder()
                .id(504L)
                .user(candidate)
                .companyName("Acme Corp")
                .jobTitle("DevOps Specialist")
                .status(ApplicationStatus.APPLIED)
                .createdAt(LocalDateTime.now().minusDays(3))
                .build();

        when(jobApplicationRepository.findByCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(app)));
        when(interviewRepository.findByApplicationCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());
        when(recruiterTaskRepository.findByCompanyIdAndStatusIn(eq(10L), any())).thenReturn(Collections.emptyList());

        // Target 504 is suppressed
        when(feedbackRepository.findActiveSuppressedTargetIds(eq(100L), any(), any(), any()))
                .thenReturn(List.of(504L));

        PageResponse<HiringActionRecommendationDto> response = service.getRecommendedHiringActions(
                recruiterPrincipal, HiringActionFilterRequest.builder().build());

        assertThat(response.getContent()).isEmpty();
    }

    @Test
    @DisplayName("Should calculate productivity overview metrics correctly")
    void testGetHiringActionOverview() {
        User candidate1 = User.builder().id(201L).name("Candidate One").build();
        JobApplication app1 = JobApplication.builder()
                .id(501L)
                .user(candidate1)
                .companyName("Acme Corp")
                .jobTitle("Engineer")
                .status(ApplicationStatus.APPLIED)
                .createdAt(LocalDateTime.now().minusDays(5))
                .build();

        when(jobApplicationRepository.findByCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(app1)));
        when(interviewRepository.findByApplicationCompanyNameIgnoreCase(eq("Acme Corp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());
        when(recruiterTaskRepository.findByCompanyIdAndStatusIn(eq(10L), any())).thenReturn(Collections.emptyList());
        when(recruiterTaskRepository.countCompletedSince(eq(10L), any(), any())).thenReturn(3L);

        HiringActionOverviewDto overview = service.getHiringActionOverview(recruiterPrincipal);

        assertThat(overview).isNotNull();
        assertThat(overview.getCompanyId()).isEqualTo(10L);
        assertThat(overview.getPendingReviewsCount()).isEqualTo(1);
        assertThat(overview.getCriticalCount()).isEqualTo(1);
        assertThat(overview.getCompletedTodayCount()).isEqualTo(3L);
    }

    @Test
    @DisplayName("Should create manual recruiter task and invalidate cache")
    void testCreateRecruiterTask() {
        CreateRecruiterTaskRequest request = CreateRecruiterTaskRequest.builder()
                .title("Follow up with Rahul on notice period")
                .candidateName("Rahul Kumar")
                .priority(HiringActionPriority.HIGH)
                .dueDate(LocalDate.now().plusDays(2))
                .notes("Check if 30 days buyout is possible")
                .build();

        RecruiterTask saved = RecruiterTask.builder()
                .id(901L)
                .company(company)
                .recruiter(recruiterUser)
                .title(request.getTitle())
                .candidateName(request.getCandidateName())
                .priority(request.getPriority())
                .status(HiringActionStatus.RECOMMENDED)
                .dueDate(request.getDueDate())
                .notes(request.getNotes())
                .build();

        when(recruiterTaskRepository.save(any(RecruiterTask.class))).thenReturn(saved);

        RecruiterTask result = service.createRecruiterTask(recruiterPrincipal, request);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(901L);
        assertThat(result.getTitle()).isEqualTo("Follow up with Rahul on notice period");
        verify(cacheInvalidationService).invalidateHiringActions(eq(100L), eq(10L));
    }

    @Test
    @DisplayName("Should toggle recruiter task completion status")
    void testToggleTaskComplete() {
        RecruiterTask task = RecruiterTask.builder()
                .id(901L)
                .company(company)
                .recruiter(recruiterUser)
                .title("Test Task")
                .status(HiringActionStatus.RECOMMENDED)
                .build();

        when(recruiterTaskRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(task));
        when(recruiterTaskRepository.save(any(RecruiterTask.class))).thenAnswer(i -> i.getArgument(0));

        RecruiterTask completed = service.toggleTaskComplete(recruiterPrincipal, 901L);
        assertThat(completed.getStatus()).isEqualTo(HiringActionStatus.COMPLETED);
        assertThat(completed.getCompletedAt()).isNotNull();

        RecruiterTask reopened = service.toggleTaskComplete(recruiterPrincipal, 901L);
        assertThat(reopened.getStatus()).isEqualTo(HiringActionStatus.IN_PROGRESS);
        assertThat(reopened.getCompletedAt()).isNull();
    }

    @Test
    @DisplayName("Should enforce tenant access and reject recruiter with no company membership")
    void testRejectRecruiterWithoutCompany() {
        when(companyMemberRepository.findByUserId(100L)).thenReturn(Collections.emptyList());

        assertThatThrownBy(() -> service.getRecommendedHiringActions(recruiterPrincipal, HiringActionFilterRequest.builder().build()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("active recruiter or company member");
    }
}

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
import com.hyrrapp.modules.interview.entity.*;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewPrepChecklistRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepOverviewDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPreparationDossierDto;
import com.hyrrapp.modules.recommendation.dto.request.InterviewPrepFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.UpdatePrepChecklistRequest;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.InterviewPrepCategory;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.impl.InterviewPrepRecommendationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.repository.UserExperienceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InterviewPrepRecommendationServiceTest {

    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private InterviewEvaluationRepository interviewEvaluationRepository;
    @Mock
    private InterviewPrepChecklistRepository prepChecklistRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private RecommendationFeedbackRepository feedbackRepository;
    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheService cacheService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @InjectMocks
    private InterviewPrepRecommendationServiceImpl interviewPrepService;

    private User interviewerUser;
    private User candidateUser;
    private UserPrincipal interviewerPrincipal;
    private Company testCompany;
    private JobApplication testApp;
    private Interview upcomingInterview;

    @BeforeEach
    void setUp() {
        interviewerUser = User.builder()
                .id(200L)
                .name("Sarah Interviewer")
                .email("sarah@company.com")
                .role(Role.INTERVIEWER)
                .build();

        candidateUser = User.builder()
                .id(300L)
                .name("Alex Engineer")
                .email("alex@candidate.com")
                .role(Role.USER)
                .build();

        interviewerPrincipal = UserPrincipal.create(interviewerUser);

        testCompany = Company.builder()
                .id(10L)
                .name("Acme Corp")
                .build();

        testApp = JobApplication.builder()
                .id(501L)
                .user(candidateUser)
                .jobTitle("Senior Java Engineer")
                .companyName("Acme Corp")
                .status(ApplicationStatus.INTERVIEW)
                .build();

        upcomingInterview = Interview.builder()
                .id(701L)
                .application(testApp)
                .interviewer(interviewerUser)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusHours(3))
                .durationMinutes(60)
                .meetingLink("https://meet.hirrapp.com/iv-701")
                .build();

        lenient().when(redisKeyService.getInterviewPrepRecommendationsKey(anyLong(), anyLong(), anyInt(), anyInt(), anyString()))
                .thenReturn("hirr:rec:test:key");
        lenient().when(redisKeyService.getInterviewPreparationDossierKey(anyLong(), anyLong()))
                .thenReturn("hirr:rec:test:dossier");
        lenient().when(redisKeyService.getInterviewPrepOverviewKey(anyLong(), anyLong()))
                .thenReturn("hirr:rec:test:overview");
        lenient().when(cacheService.get(anyString(), any()))
                .thenReturn(Optional.empty());

        CompanyMember member = CompanyMember.builder()
                .id(1L)
                .company(testCompany)
                .user(interviewerUser)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        lenient().when(companyMemberRepository.findAll()).thenReturn(List.of(member));
        lenient().when(feedbackRepository.findActiveSuppressedTargetIds(anyLong(), any(), any(), any()))
                .thenReturn(Collections.emptyList());
    }

    @Test
    @DisplayName("Should detect upcoming interview and flag as CRITICAL priority when <4 hours away and unreviewed")
    void testDetectUpcomingInterviewPreparationCritical() {
        when(interviewRepository.findByInterviewerId(200L)).thenReturn(List.of(upcomingInterview));
        when(prepChecklistRepository.findByInterviewIdAndInterviewerId(701L, 200L)).thenReturn(Optional.empty());

        InterviewPrepFilterRequest request = InterviewPrepFilterRequest.builder().page(0).size(10).build();
        PageResponse<InterviewPrepRecommendationDto> result = interviewPrepService.getInterviewPrepRecommendations(interviewerPrincipal, request);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        InterviewPrepRecommendationDto rec = result.getContent().get(0);
        assertThat(rec.getPriority()).isEqualTo(HiringActionPriority.CRITICAL);
        assertThat(rec.getPrepCategory()).isEqualTo(InterviewPrepCategory.UPCOMING_INTERVIEW_PREPARATION);
        assertThat(rec.getTitle()).contains("Alex Engineer");
        assertThat(rec.getExplanation()).contains("scheduled in").contains("hours");
        assertThat(rec.getScoreType()).isEqualTo("INTERVIEW_PREPARATION_PRIORITY");
        assertThat(rec.getActionUrl()).isEqualTo("/app/interviewer/interview-details/?id=701");
    }

    @Test
    @DisplayName("Should detect completed interview with overdue feedback exceeding 48h as CRITICAL SLA breach")
    void testDetectOverdueInterviewFeedbackCritical() {
        Interview pastInterview = Interview.builder()
                .id(702L)
                .application(testApp)
                .interviewer(interviewerUser)
                .round(InterviewRound.TECHNICAL)
                .status(InterviewStatus.COMPLETED)
                .scheduledAt(LocalDateTime.now().minusHours(52))
                .durationMinutes(45)
                .build();

        when(interviewRepository.findByInterviewerId(200L)).thenReturn(List.of(pastInterview));
        when(interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(702L, 200L)).thenReturn(false);

        InterviewPrepFilterRequest request = InterviewPrepFilterRequest.builder().page(0).size(10).build();
        PageResponse<InterviewPrepRecommendationDto> result = interviewPrepService.getInterviewPrepRecommendations(interviewerPrincipal, request);

        assertThat(result.getContent()).hasSize(1);
        InterviewPrepRecommendationDto rec = result.getContent().get(0);
        assertThat(rec.getPriority()).isEqualTo(HiringActionPriority.CRITICAL);
        assertThat(rec.getPrepCategory()).isEqualTo(InterviewPrepCategory.INTERVIEW_FEEDBACK_DEADLINE);
        assertThat(rec.getTitle()).isEqualTo("Submit Evaluation: Alex Engineer");
        assertThat(rec.getExplanation()).contains("52 hours overdue");
    }

    @Test
    @DisplayName("Should detect logistics blocker when scheduled interview is missing meeting link")
    void testDetectMissingMeetingLinkBlocker() {
        upcomingInterview.setMeetingLink(null);
        when(interviewRepository.findByInterviewerId(200L)).thenReturn(List.of(upcomingInterview));
        when(prepChecklistRepository.findByInterviewIdAndInterviewerId(701L, 200L)).thenReturn(Optional.empty());

        InterviewPrepFilterRequest request = InterviewPrepFilterRequest.builder().page(0).size(10).build();
        PageResponse<InterviewPrepRecommendationDto> result = interviewPrepService.getInterviewPrepRecommendations(interviewerPrincipal, request);

        // Expect 2 recommendations: preparation checklist + missing meeting coordinates
        assertThat(result.getContent()).hasSize(2);
        boolean hasLogisticsBlocker = result.getContent().stream()
                .anyMatch(r -> r.getPrepCategory() == InterviewPrepCategory.INTERVIEW_WORKFLOW_BLOCKER);
        assertThat(hasLogisticsBlocker).isTrue();
    }

    @Test
    @DisplayName("Should build complete interview preparation dossier with questions and rubric")
    void testGetInterviewPreparationDossier() {
        when(interviewRepository.findById(701L)).thenReturn(Optional.of(upcomingInterview));
        when(userProfileRepository.findByUserId(300L)).thenReturn(Optional.empty());
        when(userSkillRepository.findByUserIdWithSkill(300L)).thenReturn(Collections.emptyList());
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(300L)).thenReturn(Collections.emptyList());
        when(prepChecklistRepository.findByInterviewIdAndInterviewerId(701L, 200L)).thenReturn(Optional.empty());
        when(interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(701L, 200L)).thenReturn(false);

        InterviewPreparationDossierDto dossier = interviewPrepService.getInterviewPreparationDossier(interviewerPrincipal, 701L);

        assertThat(dossier).isNotNull();
        assertThat(dossier.getInterviewId()).isEqualTo(701L);
        assertThat(dossier.getCandidateName()).isEqualTo("Alex Engineer");
        assertThat(dossier.getJobTitle()).isEqualTo("Senior Java Engineer");
        assertThat(dossier.getQuestionPrompts()).isNotEmpty();
        assertThat(dossier.getRubricDimensions()).hasSize(4);
        assertThat(dossier.isEvaluationSubmitted()).isFalse();
    }

    @Test
    @DisplayName("Should update interview preparation checklist and persist completed state")
    void testUpdatePrepChecklist() {
        when(interviewRepository.findById(701L)).thenReturn(Optional.of(upcomingInterview));
        when(userRepository.findById(200L)).thenReturn(Optional.of(interviewerUser));
        when(prepChecklistRepository.findByInterviewIdAndInterviewerId(701L, 200L)).thenReturn(Optional.empty());
        when(interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(701L, 200L)).thenReturn(false);
        when(companyMemberRepository.findByUserId(200L)).thenReturn(List.of(CompanyMember.builder()
                .user(interviewerUser)
                .company(testCompany)
                .status(CompanyMemberStatus.ACTIVE)
                .build()));

        UpdatePrepChecklistRequest req = UpdatePrepChecklistRequest.builder()
                .reviewedCandidateProfile(true)
                .reviewedJobRequirements(true)
                .reviewedQuestions(true)
                .reviewedRubric(true)
                .notes("Reviewed past microservices experience")
                .markCompleted(true)
                .build();

        InterviewPreparationDossierDto result = interviewPrepService.updatePrepChecklist(interviewerPrincipal, 701L, req);

        verify(prepChecklistRepository).save(any(InterviewPrepChecklist.class));
        verify(cacheInvalidationService).invalidateInterviewPrep(eq(200L), anyLong());
        verify(cacheInvalidationService).invalidateInterviewDossier(701L);
    }

    @Test
    @DisplayName("Should calculate real overview KPIs for interviewer dashboard")
    void testGetInterviewPrepOverview() {
        when(interviewRepository.findByInterviewerId(200L)).thenReturn(List.of(upcomingInterview));
        when(prepChecklistRepository.existsByInterviewIdAndInterviewerIdAndCompletedTrue(701L, 200L)).thenReturn(false);

        InterviewPrepOverviewDto overview = interviewPrepService.getInterviewPrepOverview(interviewerPrincipal);

        assertThat(overview).isNotNull();
        assertThat(overview.getUpcomingInterviews()).isEqualTo(1);
        assertThat(overview.getPrepNeeded()).isEqualTo(1);
        assertThat(overview.getNextUpcomingInterview()).isNotNull();
        assertThat(overview.getNextUpcomingInterview().getCandidateName()).isEqualTo("Alex Engineer");
    }

    @Test
    @DisplayName("Should suppress dismissed interview recommendations")
    void testDismissRecommendationSuppression() {
        when(interviewRepository.findByInterviewerId(200L)).thenReturn(List.of(upcomingInterview));
        when(prepChecklistRepository.findByInterviewIdAndInterviewerId(701L, 200L)).thenReturn(Optional.empty());

        when(feedbackRepository.findActiveSuppressedTargetIds(
                eq(200L),
                eq(RecommendationCategory.INTERVIEW_PREPARATION),
                anySet(),
                any(LocalDateTime.class)
        )).thenReturn(List.of(701L));

        InterviewPrepFilterRequest request = InterviewPrepFilterRequest.builder().page(0).size(10).build();
        PageResponse<InterviewPrepRecommendationDto> result = interviewPrepService.getInterviewPrepRecommendations(interviewerPrincipal, request);

        // prep:interview:701 is suppressed; missing link might remain or be empty
        boolean hasPrep = result.getContent().stream().anyMatch(r -> r.getRecommendationId().equals("prep:interview:701"));
        assertThat(hasPrep).isFalse();
    }

    @Test
    @DisplayName("Should reject unauthorized interviewer from inspecting unassigned interview dossier")
    void testRejectUnauthorizedInterviewerAccess() {
        User otherInterviewer = User.builder().id(999L).name("Other").build();
        upcomingInterview.setInterviewer(otherInterviewer);

        when(interviewRepository.findById(701L)).thenReturn(Optional.of(upcomingInterview));

        assertThatThrownBy(() -> interviewPrepService.getInterviewPreparationDossier(interviewerPrincipal, 701L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied: You are not authorized to view interview #701");
    }
}

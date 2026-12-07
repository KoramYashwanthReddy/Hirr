package com.hyrrapp.modules.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.*;
import com.hyrrapp.modules.application.repository.*;
import com.hyrrapp.modules.application.service.impl.RecruitmentPipelineServiceImpl;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Verification Suite for Module 22:
 * Recruitment Pipeline and Candidate Workflow.
 * Verifies configurable stages, transition engine, recruiter assignments,
 * confidential evaluations, outbox events, and tenant security.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 22: Recruitment Pipeline & Candidate Workflow Verification")
public class RecruitmentPipelineIntegrationTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private RecruitmentStageRepository recruitmentStageRepository;
    @Mock
    private CandidateEvaluationRepository candidateEvaluationRepository;
    @Mock
    private ApplicationAssignmentHistoryRepository assignmentHistoryRepository;
    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private TransactionalOutboxService transactionalOutboxService;
    @Mock
    private ObjectProvider<TransactionalOutboxService> outboxProvider;
    @Mock
    private CacheManager cacheManager;
    @Mock
    private Cache cache;
    @Mock
    private ObjectProvider<CacheManager> cacheManagerProvider;

    private ObjectMapper objectMapper;
    private RecruitmentPipelineServiceImpl pipelineService;

    private User recruiterUser;
    private User secondRecruiterUser;
    private User externalUser;
    private User candidateUser;
    private Company testCompany;
    private JobPosting testJob;
    private JobApplication testApp;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        when(outboxProvider.getIfAvailable()).thenReturn(transactionalOutboxService);
        when(cacheManagerProvider.getIfAvailable()).thenReturn(cacheManager);
        when(cacheManager.getCache(anyString())).thenReturn(cache);

        pipelineService = new RecruitmentPipelineServiceImpl(
                jobApplicationRepository,
                recruitmentStageRepository,
                candidateEvaluationRepository,
                assignmentHistoryRepository,
                statusHistoryRepository,
                userRepository,
                companyRepository,
                jobPostingRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                new ApplicationRecruiterAuthorization(jobPostingRepository, companyAccessPolicyService, userRepository, companyMemberRepository),
                interviewRepository,
                outboxProvider,
                cacheManagerProvider,
                objectMapper
        );

        testCompany = Company.builder()
                .id(1001L)
                .name("Acme Corporation")
                .build();

        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@acme.com")
                .name("Alice Recruiter")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();

        secondRecruiterUser = User.builder()
                .id(202L)
                .email("lead.recruiter@acme.com")
                .name("Bob Hiring Manager")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();

        externalUser = User.builder()
                .id(999L)
                .email("stranger@external.com")
                .name("Mallory Intruder")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();

        candidateUser = User.builder()
                .id(301L)
                .email("candidate@example.com")
                .name("Charlie Candidate")
                .role(Role.USER)
                .enabled(true)
                .build();

        testJob = JobPosting.builder()
                .id(501L)
                .companyId(1001L)
                .title("Senior Cloud Architect")
                .status("ACTIVE")
                .build();

        testApp = JobApplication.builder()
                .id(1001L)
                .jobId(501L)
                .companyId(1001L)
                .companyName("Acme Corporation")
                .jobTitle("Senior Cloud Architect")
                .user(candidateUser)
                .status(ApplicationStatus.APPLIED)
                .assignedRecruiterId(201L)
                .version(1L)
                .createdAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusDays(2))
                .build();

        CompanyMember recruiterMember = CompanyMember.builder()
                .id(1L)
                .user(recruiterUser)
                .company(testCompany)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        CompanyMember secondMember = CompanyMember.builder()
                .id(2L)
                .user(secondRecruiterUser)
                .company(testCompany)
                .role(CompanyRole.HIRING_MANAGER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findByEmail("lead.recruiter@acme.com")).thenReturn(Optional.of(secondRecruiterUser));
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("stranger@external.com")).thenReturn(Optional.of(externalUser));

        when(userRepository.findById(201L)).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findById(202L)).thenReturn(Optional.of(secondRecruiterUser));
        when(userRepository.findById(999L)).thenReturn(Optional.of(externalUser));
        when(userRepository.findById(301L)).thenReturn(Optional.of(candidateUser));

        when(companyRepository.findById(1001L)).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(testJob));
        when(companyRepository.findAllByNameIgnoreCase("Acme Corporation")).thenReturn(List.of(testCompany));
        when(companyMemberRepository.findByUserId(201L)).thenReturn(List.of(recruiterMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(1001L, 201L)).thenReturn(Optional.of(recruiterMember));
        when(companyMemberRepository.findByUserId(202L)).thenReturn(List.of(secondMember));
        when(companyMemberRepository.findByUserId(999L)).thenReturn(Collections.emptyList());

        when(jobApplicationRepository.findById(1001L)).thenReturn(Optional.of(testApp));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> invocation.getArgument(0));

        when(recruitmentStageRepository.resolveStagesForCompany(1001L)).thenReturn(List.of(
                RecruitmentStage.builder().stageCode("APPLIED").stageName("Applied").displayOrder(1).colorCode("#6366F1").build(),
                RecruitmentStage.builder().stageCode("SCREENING").stageName("Screening").displayOrder(2).colorCode("#0EA5E9").build(),
                RecruitmentStage.builder().stageCode("SHORTLISTED").stageName("Shortlisted").displayOrder(3).colorCode("#8B5CF6").build(),
                RecruitmentStage.builder().stageCode("INTERVIEW").stageName("Interview").displayOrder(4).colorCode("#F59E0B").build(),
                RecruitmentStage.builder().stageCode("OFFER").stageName("Offer").displayOrder(5).colorCode("#10B981").build(),
                RecruitmentStage.builder().stageCode("HIRED").stageName("Hired").displayOrder(6).isTerminal(true).colorCode("#059669").build()
        ));
    }

    @Nested
    @DisplayName("1. Pipeline Board & Stage Configuration")
    class PipelineBoardTests {

        @Test
        @DisplayName("Should retrieve full pipeline board grouped by stage with candidate cards")
        void shouldRetrievePipelineBoardGroupedByStages() {
            when(jobApplicationRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(testApp)));
            when(jobApplicationRepository.count(any(org.springframework.data.jpa.domain.Specification.class))).thenReturn(1L);

            PipelineBoardResponse board = pipelineService.getPipelineBoard(1001L, null, null, null, "recruiter@acme.com");

            assertThat(board).isNotNull();
            assertThat(board.getCompanyName()).isEqualTo("Acme Corporation");
            assertThat(board.getTotalApplications()).isEqualTo(1L);
            assertThat(board.getStages()).contains("Applied", "Screening", "Shortlisted", "Interview", "Offer", "Hired");
            assertThat(board.getCandidates()).hasSize(1);
            assertThat(board.getCandidates().get(0).getName()).isEqualTo("Charlie Candidate");
            assertThat(board.getColumns()).hasSize(6);
            assertThat(board.getColumns().get(0).getApplications()).hasSize(1);
        }

        @Test
        @DisplayName("Should resolve default stages when company has no custom configuration")
        void shouldResolveDefaultStagesWhenCompanyHasNoCustomConfig() {
            when(recruitmentStageRepository.resolveStagesForCompany(1001L)).thenReturn(Collections.emptyList());
            when(recruitmentStageRepository.findByCompanyIdIsNullAndIsActiveTrueOrderByDisplayOrderAsc())
                    .thenReturn(List.of(
                            RecruitmentStage.builder().stageCode("APPLIED").stageName("Applied").displayOrder(1).build(),
                            RecruitmentStage.builder().stageCode("SCREENING").stageName("Screening").displayOrder(2).build()
                    ));

            List<RecruitmentStageDto> stages = pipelineService.getStagesForCompany(1001L, "recruiter@acme.com");

            assertThat(stages).hasSize(2);
            assertThat(stages.get(0).getStageCode()).isEqualTo("APPLIED");
        }

        @Test
        @DisplayName("Should allow configuring custom recruitment stage")
        void shouldAllowConfiguringCustomRecruitmentStage() {
            RecruitmentStageDto request = RecruitmentStageDto.builder()
                    .stageCode("TECHNICAL_ASSESSMENT")
                    .stageName("Technical Assessment")
                    .displayOrder(3)
                    .isActive(true)
                    .colorCode("#3B82F6")
                    .build();

            when(recruitmentStageRepository.findByCompanyIdAndStageCode(1001L, "TECHNICAL_ASSESSMENT"))
                    .thenReturn(Optional.empty());
            when(recruitmentStageRepository.save(any(RecruitmentStage.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            RecruitmentStageDto result = pipelineService.configureStage(1001L, request, "recruiter@acme.com");

            assertThat(result).isNotNull();
            assertThat(result.getStageCode()).isEqualTo("TECHNICAL_ASSESSMENT");
            assertThat(result.getStageName()).isEqualTo("Technical Assessment");
            verify(cache, atLeastOnce()).clear();
        }

        @Test
        @DisplayName("Should filter board by search text")
        void shouldFilterBoardBySearchText() {
            JobApplication app2 = JobApplication.builder()
                    .id(1002L)
                    .companyId(1001L)
                    .jobTitle("Product Manager")
                    .user(User.builder().name("Daniel Smith").email("daniel@example.com").build())
                    .status(ApplicationStatus.APPLIED)
                    .build();

            when(jobApplicationRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(testApp)));

            PipelineBoardResponse board = pipelineService.getPipelineBoard(1001L, null, null, "Charlie", "recruiter@acme.com");

            assertThat(board.getCandidates()).hasSize(1);
            assertThat(board.getCandidates().get(0).getName()).isEqualTo("Charlie Candidate");
        }
    }

    @Nested
    @DisplayName("2. Stage Transition Engine & Concurrency")
    class StageTransitionTests {

        @Test
        @DisplayName("Should transition application across pipeline stages")
        void shouldTransitionApplicationAcrossStages() {
            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(1001L)
                    .toStage("SCREENING")
                    .reason("Resume fits technical requirements")
                    .notes("Pass to first screening call")
                    .build();

            JobApplicationResponse response = pipelineService.moveApplicationStage(1001L, request, "recruiter@acme.com");

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SCREENING);
            verify(statusHistoryRepository).save(any(ApplicationStatusHistory.class));
            verify(transactionalOutboxService).recordEnvelope(argThat(env ->
                    env.getEventType().equals("recruitment_pipeline.stage_changed")));
            verify(cache, atLeastOnce()).clear();
        }

        @Test
        @DisplayName("Should publish shortlist event when transitioning to SHORTLISTED")
        void shouldPublishShortlistEventWhenTransitioningToShortlisted() {
            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(1001L)
                    .toStage("SHORTLISTED")
                    .reason("Passed resume and background check")
                    .build();

            pipelineService.moveApplicationStage(1001L, request, "recruiter@acme.com");

            verify(transactionalOutboxService).recordEnvelope(argThat(env ->
                    env.getEventType().equals("recruitment_pipeline.candidate_shortlisted")));
        }

        @Test
        @DisplayName("Should require rejection reason when moving to REJECTED")
        void shouldRequireRejectionReasonWhenMovingToRejected() {
            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(1001L)
                    .toStage("REJECTED")
                    .reason("")
                    .build();

            assertThatThrownBy(() -> pipelineService.moveApplicationStage(1001L, request, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("A valid rejection reason must be provided");
        }

        @Test
        @DisplayName("Should prevent transition from terminal HIRED status")
        void shouldPreventTransitionFromTerminalHiredStatus() {
            testApp.setStatus(ApplicationStatus.HIRED);

            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(1001L)
                    .toStage("SCREENING")
                    .build();

            assertThatThrownBy(() -> pipelineService.moveApplicationStage(1001L, request, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("already reached terminal status HIRED");
        }

        @Test
        @DisplayName("Should prevent recruiter from moving WITHDRAWN application")
        void shouldPreventRecruiterFromMovingWithdrawnApplication() {
            testApp.setStatus(ApplicationStatus.WITHDRAWN);

            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(1001L)
                    .toStage("SHORTLISTED")
                    .build();

            assertThatThrownBy(() -> pipelineService.moveApplicationStage(1001L, request, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("withdrawn by the candidate");
        }

        @Test
        @DisplayName("Should prevent recruiter from transitioning application to WITHDRAWN")
        void shouldPreventRecruiterFromTransitioningToWithdrawn() {
            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(1001L)
                    .toStage("WITHDRAWN")
                    .build();

            assertThatThrownBy(() -> pipelineService.moveApplicationStage(1001L, request, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Recruiters cannot transition an application to WITHDRAWN");
        }

        @Test
        @DisplayName("Should reject transition on optimistic locking failure")
        void shouldRejectTransitionOnOptimisticLockingFailure() {
            testApp.setVersion(2L);

            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(1001L)
                    .toStage("SCREENING")
                    .expectedVersion(1L)
                    .build();

            assertThatThrownBy(() -> pipelineService.moveApplicationStage(1001L, request, "recruiter@acme.com"))
                    .isInstanceOf(OptimisticLockingFailureException.class)
                    .hasMessageContaining("concurrently modified");
        }
    }

    @Nested
    @DisplayName("3. Recruiter Assignment & Tenant Boundaries")
    class RecruiterAssignmentTests {

        @Test
        @DisplayName("Should assign application to authorized company recruiter")
        void shouldAssignApplicationToAuthorizedRecruiter() {
            RecruiterAssignmentRequest request = RecruiterAssignmentRequest.builder()
                    .recruiterUserId(202L)
                    .notes("Primary recruiter for platform engineering role")
                    .build();

            JobApplicationResponse response = pipelineService.assignRecruiter(1001L, request, "recruiter@acme.com");

            assertThat(response.getAssignedRecruiterId()).isEqualTo(202L);
            verify(assignmentHistoryRepository).save(any(ApplicationAssignmentHistory.class));
            verify(transactionalOutboxService).recordEnvelope(argThat(env ->
                    env.getEventType().equals("recruitment_pipeline.recruiter_assigned")));
        }

        @Test
        @DisplayName("Should unassign recruiter from application")
        void shouldUnassignRecruiterFromApplication() {
            testApp.setAssignedRecruiterId(201L);

            JobApplicationResponse response = pipelineService.unassignRecruiter(1001L, "Releasing ownership", "recruiter@acme.com");

            assertThat(response.getAssignedRecruiterId()).isNull();
            verify(assignmentHistoryRepository).save(any(ApplicationAssignmentHistory.class));
            verify(transactionalOutboxService).recordEnvelope(argThat(env ->
                    env.getEventType().equals("recruitment_pipeline.recruiter_unassigned")));
        }

        @Test
        @DisplayName("Should reject assignment to user who does not belong to company tenant")
        void shouldRejectAssignmentToUserOutsideCompanyTenant() {
            RecruiterAssignmentRequest request = RecruiterAssignmentRequest.builder()
                    .recruiterUserId(999L)
                    .build();

            assertThatThrownBy(() -> pipelineService.assignRecruiter(1001L, request, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("not an authorized recruiter or member of company");
        }

        @Test
        @DisplayName("Should reject assignment to disabled user")
        void shouldRejectAssignmentToDisabledUser() {
            secondRecruiterUser.setEnabled(false);

            RecruiterAssignmentRequest request = RecruiterAssignmentRequest.builder()
                    .recruiterUserId(202L)
                    .build();

            assertThatThrownBy(() -> pipelineService.assignRecruiter(1001L, request, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot assign application to an inactive user account");
        }
    }

    @Nested
    @DisplayName("4. Candidate Evaluation & Confidentiality")
    class CandidateEvaluationTests {

        @Test
        @DisplayName("Should submit candidate evaluation successfully")
        void shouldSubmitCandidateEvaluationSuccessfully() {
            CandidateEvaluationRequest request = CandidateEvaluationRequest.builder()
                    .rating(5)
                    .recommendation("STRONG_HIRE")
                    .technicalScore(95)
                    .culturalScore(90)
                    .summaryNotes("Exceptional cloud architecture and concurrency design skills.")
                    .strengths("Deep distributed systems knowledge")
                    .weaknesses("None noted")
                    .build();

            when(candidateEvaluationRepository.save(any(CandidateEvaluation.class)))
                    .thenAnswer(invocation -> {
                        CandidateEvaluation ev = invocation.getArgument(0);
                        ev.setId(5001L);
                        return ev;
                    });

            CandidateEvaluationResponse response = pipelineService.addEvaluation(1001L, request, "recruiter@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getRating()).isEqualTo(5);
            assertThat(response.getRecommendation()).isEqualTo("STRONG_HIRE");
            assertThat(response.getTechnicalScore()).isEqualTo(95);
            verify(transactionalOutboxService).recordEnvelope(argThat(env ->
                    env.getEventType().equals("recruitment_pipeline.evaluation_submitted")));
        }

        @Test
        @DisplayName("Should deny candidate from submitting evaluations")
        void shouldDenyCandidateFromSubmittingEvaluations() {
            CandidateEvaluationRequest request = CandidateEvaluationRequest.builder()
                    .rating(5)
                    .summaryNotes("Self-rating")
                    .build();

            assertThatThrownBy(() -> pipelineService.addEvaluation(1001L, request, "candidate@example.com"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Candidates are not permitted to create recruiter evaluations");
        }

        @Test
        @DisplayName("Should deny candidate from viewing confidential evaluations")
        void shouldDenyCandidateFromViewingConfidentialEvaluations() {
            assertThatThrownBy(() -> pipelineService.getEvaluations(1001L, "candidate@example.com"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Candidates cannot view confidential evaluation records");
        }

        @Test
        @DisplayName("Should allow authorized reviewer to update their evaluation")
        void shouldAllowReviewerToUpdateTheirOwnEvaluation() {
            CandidateEvaluation eval = CandidateEvaluation.builder()
                    .id(5001L)
                    .reviewer(recruiterUser)
                    .rating(4)
                    .recommendation("HIRE")
                    .build();
            when(candidateEvaluationRepository.findById(5001L)).thenReturn(Optional.of(eval));
            when(candidateEvaluationRepository.save(any(CandidateEvaluation.class))).thenAnswer(inv -> inv.getArgument(0));

            CandidateEvaluationRequest updateReq = CandidateEvaluationRequest.builder()
                    .rating(5)
                    .recommendation("STRONG_HIRE")
                    .build();

            CandidateEvaluationResponse response = pipelineService.updateEvaluation(5001L, updateReq, "recruiter@acme.com");

            assertThat(response.getRating()).isEqualTo(5);
            assertThat(response.getRecommendation()).isEqualTo("STRONG_HIRE");
        }

        @Test
        @DisplayName("Should deny another reviewer from modifying someone else's evaluation")
        void shouldDenyOtherReviewerFromModifyingEvaluation() {
            CandidateEvaluation eval = CandidateEvaluation.builder()
                    .id(5001L)
                    .reviewer(recruiterUser) // Created by recruiterUser
                    .rating(4)
                    .build();
            when(candidateEvaluationRepository.findById(5001L)).thenReturn(Optional.of(eval));

            CandidateEvaluationRequest updateReq = CandidateEvaluationRequest.builder()
                    .rating(2)
                    .build();

            assertThatThrownBy(() -> pipelineService.updateEvaluation(5001L, updateReq, "lead.recruiter@acme.com"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("You are not authorized to update another reviewer's evaluation");
        }
    }

    @Nested
    @DisplayName("5. Legacy Compatibility & Aggregation")
    class LegacyCompatibilityTests {

        @Test
        @DisplayName("Should compute legacy pipeline stats for dashboard")
        void shouldComputeLegacyPipelineStatsForDashboard() {
            when(jobApplicationRepository.countByCompanyId(1001L)).thenReturn(10L);
            when(jobApplicationRepository.countByCompanyIdAndStatus(1001L, ApplicationStatus.APPLIED)).thenReturn(4L);
            when(jobApplicationRepository.countByCompanyIdAndStatus(1001L, ApplicationStatus.SCREENING)).thenReturn(2L);
            when(jobApplicationRepository.countByCompanyIdAndStatus(1001L, ApplicationStatus.INTERVIEW)).thenReturn(3L);
            when(jobApplicationRepository.countByCompanyIdAndStatus(1001L, ApplicationStatus.OFFER)).thenReturn(1L);

            Map<String, Object> stats = pipelineService.getLegacyPipelineStats(1001L, "recruiter@acme.com");

            assertThat(stats).isNotNull();
            assertThat(stats.get("total")).isEqualTo(10L);
            assertThat(stats.get("applied")).isEqualTo(4L);
            assertThat(stats.get("screening")).isEqualTo(2L);
            assertThat(stats.get("interviews")).isEqualTo(3L);
            assertThat(stats.get("offers")).isEqualTo(1L);
        }
    }
}

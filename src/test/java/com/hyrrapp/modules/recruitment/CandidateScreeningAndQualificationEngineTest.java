package com.hyrrapp.modules.recruitment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.candidate.dto.CandidateCertificationDto;
import com.hyrrapp.modules.candidate.dto.CandidateEducationDto;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.dto.CandidateSkillDto;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.ApplicationScreeningAssessment;
import com.hyrrapp.modules.recruitment.entity.JobScreeningCriteria;
import com.hyrrapp.modules.recruitment.entity.JobScreeningCriterionItem;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.ApplicationScreeningAssessmentRepository;
import com.hyrrapp.modules.recruitment.repository.ApplicationScreeningItemAssessmentRepository;
import com.hyrrapp.modules.recruitment.repository.JobScreeningCriteriaRepository;
import com.hyrrapp.modules.recruitment.repository.JobScreeningCriterionItemRepository;
import com.hyrrapp.modules.recruitment.service.CandidateScreeningRulesEngine;
import com.hyrrapp.modules.recruitment.service.impl.CandidateScreeningRulesEngineImpl;
import com.hyrrapp.modules.recruitment.service.impl.ScreeningWorkflowServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 17 — Candidate Screening, Qualification & Assessment Rules Engine Tests")
class CandidateScreeningAndQualificationEngineTest {

    @Mock
    private JobScreeningCriteriaRepository criteriaRepository;

    @Mock
    private JobScreeningCriterionItemRepository itemRepository;

    @Mock
    private ApplicationScreeningAssessmentRepository assessmentRepository;

    @Mock
    private ApplicationScreeningItemAssessmentRepository itemAssessmentRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private ObjectProvider<NotificationService> notificationServiceProvider;

    @Mock
    private ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;

    @Mock
    private ObjectProvider<CandidateScreeningRulesEngine> candidateScreeningRulesEngineProvider;

    @Mock
    private ObjectProvider<ApplicationLifecycleEngine> applicationLifecycleEngineProvider;

    @Mock
    private ObjectProvider<CandidateProfileService> candidateProfileServiceProvider;

    @Mock
    private CandidateProfileService candidateProfileService;

    @Mock
    private ApplicationLifecycleEngine applicationLifecycleEngine;

    private ObjectMapper objectMapper;
    private CandidateScreeningRulesEngineImpl rulesEngine;
    private ScreeningWorkflowServiceImpl screeningWorkflowService;

    private User recruiterUser;
    private JobPosting testJob;
    private JobApplication testApplication;
    private JobScreeningCriteria activeCriteria;
    private CandidateProfileDto qualifiedProfile;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        lenient().when(candidateProfileServiceProvider.getIfAvailable()).thenReturn(candidateProfileService);
        lenient().when(applicationLifecycleEngineProvider.getIfAvailable()).thenReturn(applicationLifecycleEngine);

        rulesEngine = new CandidateScreeningRulesEngineImpl(
                jobApplicationRepository,
                criteriaRepository,
                candidateProfileServiceProvider,
                objectMapper
        );

        lenient().when(candidateScreeningRulesEngineProvider.getIfAvailable()).thenReturn(rulesEngine);

        screeningWorkflowService = new ScreeningWorkflowServiceImpl(
                criteriaRepository,
                itemRepository,
                assessmentRepository,
                itemAssessmentRepository,
                jobPostingRepository,
                jobApplicationRepository,
                userRepository,
                companyAccessPolicyService,
                notificationServiceProvider,
                auditLogRepositoryProvider,
                candidateScreeningRulesEngineProvider,
                applicationLifecycleEngineProvider
        );

        recruiterUser = User.builder()
                .id(10L)
                .email("recruiter@acme.com")
                .name("Alice Recruiter")
                .role(Role.RECRUITER)
                .active(true)
                .build();

        lenient().when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));

        testJob = JobPosting.builder()
                .id(501L)
                .companyId(100L)
                .title("Senior Java Architect")
                .location("New York, NY")
                .status("PUBLISHED")
                .build();

        User candidateUser = User.builder()
                .id(201L)
                .email("candidate@example.com")
                .name("John Candidate")
                .role(Role.USER)
                .active(true)
                .build();

        testApplication = JobApplication.builder()
                .id(1001L)
                .jobId(501L)
                .companyId(100L)
                .user(candidateUser)
                .status(ApplicationStatus.APPLIED)
                .version(1L)
                .formAnswersJson("{\"work_auth\":\"Yes - US Citizen\",\"years_experience\":\"6\",\"willing_to_relocate\":\"true\"}")
                .build();

        // Standard 4-item rubric
        activeCriteria = JobScreeningCriteria.builder()
                .id(301L)
                .jobId(501L)
                .companyId(100L)
                .version(1)
                .title("Standard Technical Screening")
                .minimumPassingScore(BigDecimal.valueOf(70.0))
                .isWeighted(true)
                .isActive(true)
                .items(new ArrayList<>())
                .build();

        JobScreeningCriterionItem expItem = JobScreeningCriterionItem.builder()
                .id(1L)
                .criteria(activeCriteria)
                .name("Years of Experience")
                .category(ScreeningCriterionCategory.EXPERIENCE)
                .minScore(5)
                .maxScore(5)
                .weight(30)
                .isRequired(true)
                .ruleType(CriterionRuleType.NUMERIC_THRESHOLD)
                .build();

        JobScreeningCriterionItem skillItem = JobScreeningCriterionItem.builder()
                .id(2L)
                .criteria(activeCriteria)
                .name("Spring Boot")
                .category(ScreeningCriterionCategory.SKILL)
                .minScore(1)
                .maxScore(5)
                .weight(30)
                .isRequired(true)
                .ruleType(CriterionRuleType.PASS_FAIL)
                .build();

        JobScreeningCriterionItem eduItem = JobScreeningCriterionItem.builder()
                .id(3L)
                .criteria(activeCriteria)
                .name("Computer Science")
                .category(ScreeningCriterionCategory.QUALIFICATION)
                .minScore(1)
                .maxScore(5)
                .weight(20)
                .isRequired(false)
                .ruleType(CriterionRuleType.PASS_FAIL)
                .build();

        JobScreeningCriterionItem authItem = JobScreeningCriterionItem.builder()
                .id(4L)
                .criteria(activeCriteria)
                .name("Work Authorization")
                .category(ScreeningCriterionCategory.WORK_AUTHORIZATION)
                .minScore(1)
                .maxScore(5)
                .weight(20)
                .isRequired(true)
                .ruleType(CriterionRuleType.PASS_FAIL)
                .build();

        activeCriteria.getItems().addAll(List.of(expItem, skillItem, eduItem, authItem));

        qualifiedProfile = CandidateProfileDto.builder()
                .candidateId(201L)
                .totalYearsOfExperience(7)
                .skills(List.of(
                        CandidateSkillDto.builder().skillName("Spring Boot").proficiencyLevel("EXPERT").build(),
                        CandidateSkillDto.builder().skillName("Java").proficiencyLevel("EXPERT").build()
                ))
                .educations(List.of(
                        CandidateEducationDto.builder().degree("B.S.").fieldOfStudy("Computer Science").institution("MIT").build()
                ))
                .certifications(List.of(
                        CandidateCertificationDto.builder().name("AWS Certified Developer").build()
                ))
                .city("New York")
                .country("USA")
                .build();
    }

    @Nested
    @DisplayName("1. Deterministic Qualification Rule Evaluation")
    class QualificationEvaluationTests {

        @Test
        @DisplayName("Fully qualified candidate passes all criteria and achieves score >= passing threshold")
        void testFullyQualifiedCandidatePasses() {
            CandidateScreeningEvaluationResultDto result = rulesEngine.evaluateCandidateAgainstCriteria(
                    testApplication, activeCriteria, qualifiedProfile);

            assertThat(result).isNotNull();
            assertThat(result.getOverallResult()).isEqualTo(EvaluationOutcome.PASS);
            assertThat(result.getIsQualified()).isTrue();
            assertThat(result.getTotalScore()).isGreaterThanOrEqualTo(BigDecimal.valueOf(70.0));
            assertThat(result.getPassedCriteriaCount()).isEqualTo(4);
            assertThat(result.getFailedCriteriaCount()).isEqualTo(0);
            assertThat(result.getIncompleteCount()).isEqualTo(0);
        }

        @Test
        @DisplayName("Candidate with experience below required threshold fails evaluation")
        void testCandidateWithInsufficientExperienceFails() {
            CandidateProfileDto juniorProfile = CandidateProfileDto.builder()
                    .candidateId(201L)
                    .totalYearsOfExperience(2) // Requires 5
                    .skills(List.of(CandidateSkillDto.builder().skillName("Spring Boot").build()))
                    .educations(List.of(CandidateEducationDto.builder().fieldOfStudy("Computer Science").build()))
                    .build();

            CandidateScreeningEvaluationResultDto result = rulesEngine.evaluateCandidateAgainstCriteria(
                    testApplication, activeCriteria, juniorProfile);

            assertThat(result).isNotNull();
            assertThat(result.getOverallResult()).isEqualTo(EvaluationOutcome.FAIL);
            assertThat(result.getIsQualified()).isFalse();

            ScreeningItemEvaluationOutcomeDto expOutcome = result.getItemOutcomes().stream()
                    .filter(o -> o.getCategory() == ScreeningCriterionCategory.EXPERIENCE)
                    .findFirst().orElseThrow();
            assertThat(expOutcome.getStatus()).isEqualTo(EvaluationOutcome.FAIL);
            assertThat(expOutcome.getReasonCode()).isEqualTo("EXPERIENCE_BELOW_THRESHOLD");
            assertThat(expOutcome.getCandidateValue()).isEqualTo("2 years");
        }

        @Test
        @DisplayName("Missing candidate profile data results in INCOMPLETE status with missingData flag")
        void testMissingCandidateDataResultsInIncomplete() {
            CandidateProfileDto emptyProfile = CandidateProfileDto.builder()
                    .candidateId(201L)
                    .totalYearsOfExperience(null)
                    .skills(null)
                    .educations(null)
                    .build();

            CandidateScreeningEvaluationResultDto result = rulesEngine.evaluateCandidateAgainstCriteria(
                    testApplication, activeCriteria, emptyProfile);

            assertThat(result).isNotNull();
            assertThat(result.getOverallResult()).isEqualTo(EvaluationOutcome.INCOMPLETE);
            assertThat(result.getIsQualified()).isFalse();

            ScreeningItemEvaluationOutcomeDto expOutcome = result.getItemOutcomes().stream()
                    .filter(o -> o.getCategory() == ScreeningCriterionCategory.EXPERIENCE)
                    .findFirst().orElseThrow();
            assertThat(expOutcome.getStatus()).isEqualTo(EvaluationOutcome.INCOMPLETE);
            assertThat(expOutcome.getMissingData()).isTrue();
            assertThat(expOutcome.getReasonCode()).isEqualTo("EXPERIENCE_DATA_MISSING");
        }

        @Test
        @DisplayName("Evaluation handles jobs with no configured criteria gracefully")
        void testJobWithNoCriteriaEvaluatesAsPass() {
            CandidateScreeningEvaluationResultDto result = rulesEngine.evaluateCandidateAgainstCriteria(
                    testApplication, null, qualifiedProfile);

            assertThat(result).isNotNull();
            assertThat(result.getOverallResult()).isEqualTo(EvaluationOutcome.PASS);
            assertThat(result.getIsQualified()).isTrue();
            assertThat(result.getTotalScore()).isEqualTo(BigDecimal.valueOf(100.00));
        }

        @Test
        @DisplayName("Evaluation is 100% deterministic across multiple runs with identical data")
        void testEvaluationIsDeterministic() {
            CandidateScreeningEvaluationResultDto run1 = rulesEngine.evaluateCandidateAgainstCriteria(
                    testApplication, activeCriteria, qualifiedProfile);
            CandidateScreeningEvaluationResultDto run2 = rulesEngine.evaluateCandidateAgainstCriteria(
                    testApplication, activeCriteria, qualifiedProfile);

            assertThat(run1.getOverallResult()).isEqualTo(run2.getOverallResult());
            assertThat(run1.getTotalScore()).isEqualTo(run2.getTotalScore());
            assertThat(run1.getIsQualified()).isEqualTo(run2.getIsQualified());
            assertThat(run1.getItemOutcomes().size()).isEqualTo(run2.getItemOutcomes().size());
        }
    }

    @Nested
    @DisplayName("2. Screening Criteria Configuration & Validation")
    class CriteriaConfigurationTests {

        @Test
        @DisplayName("Configures valid screening criteria with multiple items successfully")
        void testConfigureScreeningCriteriaSuccess() {
            when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(testJob));
            when(criteriaRepository.findByJobIdAndIsActiveTrue(501L)).thenReturn(Optional.empty());
            when(criteriaRepository.save(any(JobScreeningCriteria.class))).thenAnswer(inv -> {
                JobScreeningCriteria c = inv.getArgument(0);
                c.setId(401L);
                return c;
            });

            ScreeningCriteriaDto dto = ScreeningCriteriaDto.builder()
                    .title("Backend Screening v1")
                    .minimumPassingScore(BigDecimal.valueOf(75.0))
                    .items(List.of(
                            ScreeningCriterionItemDto.builder()
                                    .name("Core Java")
                                    .category(ScreeningCriterionCategory.SKILL)
                                    .weight(40)
                                    .minScore(1)
                                    .maxScore(5)
                                    .isRequired(true)
                                    .build()
                    ))
                    .build();

            ScreeningCriteriaDto saved = screeningWorkflowService.configureScreeningCriteria(
                    100L, 501L, dto, "recruiter@acme.com");

            assertThat(saved).isNotNull();
            assertThat(saved.getTitle()).isEqualTo("Backend Screening v1");
            verify(jobPostingRepository).save(argThat(j -> Boolean.TRUE.equals(j.getHasScreeningQuestions())));
        }

        @Test
        @DisplayName("Rejects criteria with blank criterion name")
        void testRejectCriteriaWithBlankName() {
            when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(testJob));

            ScreeningCriteriaDto dto = ScreeningCriteriaDto.builder()
                    .title("Invalid Criteria")
                    .items(List.of(
                            ScreeningCriterionItemDto.builder()
                                    .name("   ")
                                    .category(ScreeningCriterionCategory.SKILL)
                                    .build()
                    ))
                    .build();

            assertThatThrownBy(() -> screeningWorkflowService.configureScreeningCriteria(
                    100L, 501L, dto, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("name cannot be blank");
        }

        @Test
        @DisplayName("Rejects criteria with negative item weight")
        void testRejectCriteriaWithNegativeWeight() {
            when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(testJob));

            ScreeningCriteriaDto dto = ScreeningCriteriaDto.builder()
                    .title("Invalid Weight")
                    .items(List.of(
                            ScreeningCriterionItemDto.builder()
                                    .name("Architecture")
                                    .weight(-10)
                                    .build()
                    ))
                    .build();

            assertThatThrownBy(() -> screeningWorkflowService.configureScreeningCriteria(
                    100L, 501L, dto, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("weight cannot be negative");
        }

        @Test
        @DisplayName("Rejects criteria with minScore greater than maxScore")
        void testRejectCriteriaWithMinGreaterThanMax() {
            when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(testJob));

            ScreeningCriteriaDto dto = ScreeningCriteriaDto.builder()
                    .title("Invalid Scores")
                    .items(List.of(
                            ScreeningCriterionItemDto.builder()
                                    .name("Problem Solving")
                                    .minScore(10)
                                    .maxScore(5)
                                    .build()
                    ))
                    .build();

            assertThatThrownBy(() -> screeningWorkflowService.configureScreeningCriteria(
                    100L, 501L, dto, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("minScore cannot exceed maxScore");
        }
    }

    @Nested
    @DisplayName("3. Assessment Submission & Module 14 Lifecycle Integration")
    class AssessmentSubmissionTests {

        @Test
        @DisplayName("Shortlist recommendation delegates state transition to Module 14 ApplicationLifecycleEngine")
        void testShortlistDelegatesToLifecycleEngine() {
            when(jobApplicationRepository.findById(1001L)).thenReturn(Optional.of(testApplication));
            when(criteriaRepository.findByJobIdAndIsActiveTrue(501L)).thenReturn(Optional.of(activeCriteria));
            when(assessmentRepository.findByApplicationId(1001L)).thenReturn(Optional.empty());
            when(assessmentRepository.save(any(ApplicationScreeningAssessment.class))).thenAnswer(inv -> inv.getArgument(0));

            ScreeningAssessmentSubmitRequest request = ScreeningAssessmentSubmitRequest.builder()
                    .applicationId(1001L)
                    .recommendation(ScreeningRecommendation.SHORTLIST)
                    .summaryNotes("Candidate demonstrated superior domain and architectural mastery.")
                    .items(List.of(
                            ScreeningAssessmentItemDto.builder().criterionItemId(1L).passed(true).score(5).build(),
                            ScreeningAssessmentItemDto.builder().criterionItemId(2L).passed(true).score(5).build()
                    ))
                    .build();

            ScreeningAssessmentDto response = screeningWorkflowService.submitAssessment(
                    100L, request, "recruiter@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(ScreeningAssessmentStatus.COMPLETED);
            assertThat(response.getRecommendation()).isEqualTo(ScreeningRecommendation.SHORTLIST);

            ArgumentCaptor<ApplicationTransitionCommand> cmdCaptor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine).executeTransition(cmdCaptor.capture());

            ApplicationTransitionCommand captured = cmdCaptor.getValue();
            assertThat(captured.getApplicationId()).isEqualTo(1001L);
            assertThat(captured.getTargetStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
            assertThat(captured.getActorEmail()).isEqualTo("recruiter@acme.com");
            assertThat(captured.getReason()).contains("Candidate Shortlisted");
        }

        @Test
        @DisplayName("Reject recommendation delegates state transition to Module 14 ApplicationLifecycleEngine")
        void testRejectDelegatesToLifecycleEngine() {
            when(jobApplicationRepository.findById(1001L)).thenReturn(Optional.of(testApplication));
            when(criteriaRepository.findByJobIdAndIsActiveTrue(501L)).thenReturn(Optional.of(activeCriteria));
            when(assessmentRepository.findByApplicationId(1001L)).thenReturn(Optional.empty());
            when(assessmentRepository.save(any(ApplicationScreeningAssessment.class))).thenAnswer(inv -> inv.getArgument(0));

            ScreeningAssessmentSubmitRequest request = ScreeningAssessmentSubmitRequest.builder()
                    .applicationId(1001L)
                    .recommendation(ScreeningRecommendation.REJECT)
                    .summaryNotes("Candidate lacked requisite experience in distributed architectures.")
                    .items(List.of(
                            ScreeningAssessmentItemDto.builder().criterionItemId(1L).passed(false).score(1).build(),
                            ScreeningAssessmentItemDto.builder().criterionItemId(2L).passed(false).score(1).build()
                    ))
                    .build();

            ScreeningAssessmentDto response = screeningWorkflowService.submitAssessment(
                    100L, request, "recruiter@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getRecommendation()).isEqualTo(ScreeningRecommendation.REJECT);

            ArgumentCaptor<ApplicationTransitionCommand> cmdCaptor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine).executeTransition(cmdCaptor.capture());

            ApplicationTransitionCommand captured = cmdCaptor.getValue();
            assertThat(captured.getApplicationId()).isEqualTo(1001L);
            assertThat(captured.getTargetStatus()).isEqualTo(ApplicationStatus.REJECTED);
            assertThat(captured.getReason()).contains("Failed screening assessment");
        }

        @Test
        @DisplayName("Second review request marks assessment as NEEDS_REVIEW without premature status change")
        void testSecondReviewRequest() {
            when(jobApplicationRepository.findById(1001L)).thenReturn(Optional.of(testApplication));
            when(criteriaRepository.findByJobIdAndIsActiveTrue(501L)).thenReturn(Optional.of(activeCriteria));
            when(assessmentRepository.findByApplicationId(1001L)).thenReturn(Optional.empty());
            when(assessmentRepository.save(any(ApplicationScreeningAssessment.class))).thenAnswer(inv -> inv.getArgument(0));

            ScreeningAssessmentSubmitRequest request = ScreeningAssessmentSubmitRequest.builder()
                    .applicationId(1001L)
                    .requestSecondReview(true)
                    .secondReviewerId(15L)
                    .summaryNotes("Borderline score, requesting senior hiring manager second review.")
                    .items(List.of(
                            ScreeningAssessmentItemDto.builder().criterionItemId(1L).passed(true).score(4).build()
                    ))
                    .build();

            ScreeningAssessmentDto response = screeningWorkflowService.submitAssessment(
                    100L, request, "recruiter@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(ScreeningAssessmentStatus.NEEDS_REVIEW);
            assertThat(response.getIsSecondReviewRequested()).isTrue();
            assertThat(response.getSecondReviewerId()).isEqualTo(15L);

            verify(applicationLifecycleEngine, never()).executeTransition(any());
        }
    }

    @Nested
    @DisplayName("4. Tenant Isolation & Authorization Guardrails")
    class SecurityAndTenantIsolationTests {

        @Test
        @DisplayName("Denies access when recruiter attempts to configure criteria for another company's job")
        void testCrossCompanyCriteriaConfigurationDenied() {
            JobPosting foreignJob = JobPosting.builder()
                    .id(601L)
                    .companyId(999L) // Different company
                    .title("Competitor Role")
                    .build();

            when(jobPostingRepository.findById(601L)).thenReturn(Optional.of(foreignJob));

            ScreeningCriteriaDto dto = ScreeningCriteriaDto.builder().title("Malicious Attempt").build();

            assertThatThrownBy(() -> screeningWorkflowService.configureScreeningCriteria(
                    100L, 601L, dto, "recruiter@acme.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not belong to specified company");
        }

        @Test
        @DisplayName("Denies access when recruiter attempts to evaluate application belonging to another company")
        void testCrossCompanyApplicationEvaluationDenied() {
            JobApplication foreignApp = JobApplication.builder()
                    .id(2001L)
                    .companyId(999L) // Different company
                    .jobId(601L)
                    .build();

            when(jobApplicationRepository.findById(2001L)).thenReturn(Optional.of(foreignApp));

            assertThatThrownBy(() -> screeningWorkflowService.evaluateApplication(
                    100L, 2001L, "recruiter@acme.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not belong to specified company");
        }
    }
}


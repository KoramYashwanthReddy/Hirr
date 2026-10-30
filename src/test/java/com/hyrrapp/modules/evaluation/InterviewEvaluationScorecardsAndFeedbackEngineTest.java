package com.hyrrapp.modules.evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.evaluation.dto.*;
import com.hyrrapp.modules.evaluation.entity.*;
import com.hyrrapp.modules.evaluation.repository.EvaluationRevisionHistoryRepository;
import com.hyrrapp.modules.evaluation.repository.ScorecardCriterionRepository;
import com.hyrrapp.modules.evaluation.repository.ScorecardRepository;
import com.hyrrapp.modules.evaluation.service.InterviewEvaluationEngine;
import com.hyrrapp.modules.evaluation.service.ScorecardService;
import com.hyrrapp.modules.evaluation.service.impl.InterviewEvaluationEngineImpl;
import com.hyrrapp.modules.evaluation.service.impl.ScorecardServiceImpl;
import com.hyrrapp.modules.interview.entity.*;
import com.hyrrapp.modules.interview.enums.AssignmentStatus;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import com.hyrrapp.modules.interview.enums.InterviewerAssignmentRole;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationDraftRepository;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 23 — Interview Evaluation, Scorecards & Structured Feedback Engine Tests")
class InterviewEvaluationScorecardsAndFeedbackEngineTest {

    @Mock
    private ScorecardRepository scorecardRepository;

    @Mock
    private ScorecardCriterionRepository scorecardCriterionRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private InterviewAssignmentRepository interviewAssignmentRepository;

    @Mock
    private InterviewEvaluationRepository interviewEvaluationRepository;

    @Mock
    private InterviewEvaluationDraftRepository interviewEvaluationDraftRepository;

    @Mock
    private EvaluationRevisionHistoryRepository evaluationRevisionHistoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyRepository companyRepository;

    private ObjectMapper objectMapper;
    private ScorecardService scorecardService;
    private InterviewEvaluationEngine evaluationEngine;

    private Company testCompany;
    private User recruiterUser;
    private User interviewerUser1;
    private User interviewerUser2;
    private User candidateUser;
    private Interview testInterview;
    private Scorecard technicalScorecard;
    private ScorecardCriterion criterionProblemSolving;
    private ScorecardCriterion criterionSystemDesign;
    private ScorecardCriterion criterionCommunication;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        scorecardService = new ScorecardServiceImpl(scorecardRepository, scorecardCriterionRepository);
        evaluationEngine = new InterviewEvaluationEngineImpl(
                interviewRepository,
                interviewAssignmentRepository,
                interviewEvaluationRepository,
                interviewEvaluationDraftRepository,
                evaluationRevisionHistoryRepository,
                userRepository,
                companyMemberRepository,
                scorecardService,
                scorecardRepository,
                objectMapper
        );

        testCompany = Company.builder()
                .id(100L)
                .name("Acme Corporation")
                .build();

        CompanyMember recruiterMember = CompanyMember.builder()
                .id(1L)
                .company(testCompany)
                .build();

        recruiterUser = User.builder()
                .id(1L)
                .email("recruiter@acme.com")
                .firstName("Rachel")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .companyMembers(List.of(recruiterMember))
                .build();

        CompanyMember interviewerMember1 = CompanyMember.builder()
                .id(2L)
                .company(testCompany)
                .build();

        interviewerUser1 = User.builder()
                .id(2L)
                .email("alice.interviewer@acme.com")
                .firstName("Alice")
                .lastName("Engineer")
                .role(Role.INTERVIEWER)
                .companyMembers(List.of(interviewerMember1))
                .build();

        CompanyMember interviewerMember2 = CompanyMember.builder()
                .id(3L)
                .company(testCompany)
                .build();

        interviewerUser2 = User.builder()
                .id(3L)
                .email("bob.interviewer@acme.com")
                .firstName("Bob")
                .lastName("Architect")
                .role(Role.INTERVIEWER)
                .companyMembers(List.of(interviewerMember2))
                .build();

        candidateUser = User.builder()
                .id(99L)
                .email("candidate@example.com")
                .firstName("Charlie")
                .lastName("Candidate")
                .role(Role.USER)
                .companyMembers(Collections.emptyList())
                .build();

        JobApplication application = JobApplication.builder()
                .id(500L)
                .companyId(100L)
                .user(candidateUser)
                .build();

        testInterview = Interview.builder()
                .id(10L)
                .companyId(100L)
                .application(application)
                .applicationId(500L)
                .round(InterviewRound.TECHNICAL)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(1))
                .durationMinutes(60)
                .build();

        technicalScorecard = Scorecard.builder()
                .id(1L)
                .companyId(100L)
                .title("Senior Backend Engineering Scorecard")
                .description("Technical assessment for Senior Java developers")
                .roundType(InterviewRoundType.TECHNICAL)
                .version(1)
                .status(ScorecardStatus.PUBLISHED)
                .createdByUserId(1L)
                .criteria(new ArrayList<>())
                .build();

        criterionProblemSolving = ScorecardCriterion.builder()
                .id(101L)
                .scorecard(technicalScorecard)
                .category(CompetencyCategory.PROBLEM_SOLVING)
                .name("Data Structures & Algorithms")
                .ratingScaleMin(1)
                .ratingScaleMax(5)
                .isRequired(true)
                .requiresWrittenEvidence(true)
                .minEvidenceLength(20)
                .weight(new BigDecimal("1.50"))
                .sequenceOrder(1)
                .build();

        criterionSystemDesign = ScorecardCriterion.builder()
                .id(102L)
                .scorecard(technicalScorecard)
                .category(CompetencyCategory.SYSTEM_DESIGN)
                .name("Distributed Systems Architecture")
                .ratingScaleMin(1)
                .ratingScaleMax(5)
                .isRequired(false)
                .requiresWrittenEvidence(false)
                .weight(new BigDecimal("1.00"))
                .sequenceOrder(2)
                .build();

        criterionCommunication = ScorecardCriterion.builder()
                .id(103L)
                .scorecard(technicalScorecard)
                .category(CompetencyCategory.COMMUNICATION)
                .name("Technical Communication")
                .ratingScaleMin(1)
                .ratingScaleMax(5)
                .isRequired(true)
                .requiresWrittenEvidence(false)
                .weight(new BigDecimal("1.00"))
                .sequenceOrder(3)
                .build();

        technicalScorecard.addCriterion(criterionProblemSolving);
        technicalScorecard.addCriterion(criterionSystemDesign);
        technicalScorecard.addCriterion(criterionCommunication);
    }

    // =========================================================================
    // 1. Scorecard Engine & Versioning Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Scorecard Engine & Versioning Tests")
    class ScorecardEngineTests {

        @Test
        @DisplayName("createDraftScorecard: successfully creates draft with validated criteria")
        void createDraftScorecard_Success() {
            ScorecardRequest request = ScorecardRequest.builder()
                    .title("Frontend Vue & React Scorecard")
                    .description("Evaluation rubric for Frontend engineers")
                    .roundType(InterviewRoundType.TECHNICAL)
                    .criteria(List.of(
                            ScorecardCriterionDto.builder()
                                    .category(CompetencyCategory.TECHNICAL_SKILLS)
                                    .name("CSS & Responsive Layouts")
                                    .ratingScaleMin(1)
                                    .ratingScaleMax(5)
                                    .isRequired(true)
                                    .requiresWrittenEvidence(true)
                                    .minEvidenceLength(20)
                                    .weight(new BigDecimal("1.00"))
                                    .build()
                    ))
                    .build();

            when(scorecardRepository.existsByCompanyIdAndTitleAndVersion(100L, request.getTitle(), 1)).thenReturn(false);
            when(scorecardRepository.save(any(Scorecard.class))).thenAnswer(invocation -> {
                Scorecard s = invocation.getArgument(0);
                s.setId(55L);
                return s;
            });

            ScorecardResponse response = scorecardService.createDraftScorecard(request, 100L, 1L);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(55L);
            assertThat(response.getTitle()).isEqualTo("Frontend Vue & React Scorecard");
            assertThat(response.getStatus()).isEqualTo(ScorecardStatus.DRAFT);
            assertThat(response.getCriteria()).hasSize(1);
        }

        @Test
        @DisplayName("createDraftScorecard: rejects duplicate scorecard title within company")
        void createDraftScorecard_DuplicateTitle_Throws() {
            ScorecardRequest request = ScorecardRequest.builder()
                    .title("Senior Backend Engineering Scorecard")
                    .roundType(InterviewRoundType.TECHNICAL)
                    .criteria(List.of(ScorecardCriterionDto.builder().category(CompetencyCategory.TECHNICAL_SKILLS).name("Java").build()))
                    .build();

            when(scorecardRepository.existsByCompanyIdAndTitleAndVersion(100L, request.getTitle(), 1)).thenReturn(true);

            assertThatThrownBy(() -> scorecardService.createDraftScorecard(request, 100L, 1L))
                    .isInstanceOf(DuplicateResourceException.class)
                    .hasMessageContaining("already exists");
        }

        @Test
        @DisplayName("updateDraftScorecard: rejects updating published scorecard directly")
        void updateDraftScorecard_Published_Throws() {
            Scorecard published = Scorecard.builder()
                    .id(22L)
                    .companyId(100L)
                    .title("Published Scorecard")
                    .status(ScorecardStatus.PUBLISHED)
                    .criteria(new ArrayList<>())
                    .build();

            when(scorecardRepository.findById(22L)).thenReturn(Optional.of(published));

            ScorecardRequest request = ScorecardRequest.builder()
                    .title("Modified Scorecard")
                    .roundType(InterviewRoundType.TECHNICAL)
                    .criteria(List.of(ScorecardCriterionDto.builder().category(CompetencyCategory.TECHNICAL_SKILLS).name("Java").build()))
                    .build();

            assertThatThrownBy(() -> scorecardService.updateDraftScorecard(22L, request, 100L, 1L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot edit a published or archived scorecard");
        }

        @Test
        @DisplayName("publishScorecard: publishes draft scorecard with criteria")
        void publishScorecard_Success() {
            Scorecard draft = Scorecard.builder()
                    .id(33L)
                    .companyId(100L)
                    .title("Draft To Publish")
                    .status(ScorecardStatus.DRAFT)
                    .criteria(new ArrayList<>(List.of(criterionProblemSolving)))
                    .build();

            when(scorecardRepository.findById(33L)).thenReturn(Optional.of(draft));
            when(scorecardRepository.save(any(Scorecard.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ScorecardResponse response = scorecardService.publishScorecard(33L, 100L, 1L);

            assertThat(response.getStatus()).isEqualTo(ScorecardStatus.PUBLISHED);
        }

        @Test
        @DisplayName("validateCriterion: rejects rating scale where min >= max")
        void criterionValidation_MinGreaterThanMax_Throws() {
            ScorecardRequest request = ScorecardRequest.builder()
                    .title("Invalid Scorecard")
                    .roundType(InterviewRoundType.TECHNICAL)
                    .criteria(List.of(
                            ScorecardCriterionDto.builder()
                                    .category(CompetencyCategory.TECHNICAL_SKILLS)
                                    .name("Invalid Scale")
                                    .ratingScaleMin(5)
                                    .ratingScaleMax(3)
                                    .build()
                    ))
                    .build();

            when(scorecardRepository.existsByCompanyIdAndTitleAndVersion(100L, request.getTitle(), 1)).thenReturn(false);

            assertThatThrownBy(() -> scorecardService.createDraftScorecard(request, 100L, 1L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Rating scale min must be strictly less than rating scale max");
        }
    }

    // =========================================================================
    // 2. Evaluation Submission & Evidence Validation Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Evaluation Submission & Evidence Validation Tests")
    class EvaluationSubmissionTests {

        @Test
        @DisplayName("submitEvaluation: validates criteria, computes weighted score and marks SUBMITTED")
        void submitEvaluation_Valid_Success() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(interviewerUser1));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));
            when(interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(true);
            when(interviewEvaluationRepository.findByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(Optional.empty());
            when(scorecardRepository.findById(1L)).thenReturn(Optional.of(technicalScorecard));

            when(interviewEvaluationRepository.save(any(InterviewEvaluation.class))).thenAnswer(invocation -> {
                InterviewEvaluation e = invocation.getArgument(0);
                e.setId(88L);
                return e;
            });

            when(interviewAssignmentRepository.findByInterviewId(10L)).thenReturn(List.of(
                    InterviewAssignment.builder().interviewId(10L).interviewerId(2L).status(AssignmentStatus.ASSIGNED).build()
            ));
            when(interviewEvaluationRepository.findByInterviewId(10L)).thenReturn(List.of(
                    InterviewEvaluation.builder().status(EvaluationStatus.SUBMITTED).build()
            ));

            EvaluationSubmitRequest request = EvaluationSubmitRequest.builder()
                    .scorecardId(1L)
                    .criterionResponses(List.of(
                            EvaluationCriterionResponseDto.builder()
                                    .criterionId(101L)
                                    .score(5)
                                    .evidence("Demonstrated exceptional algorithmic analysis, optimal O(N) complexity")
                                    .build(),
                            EvaluationCriterionResponseDto.builder()
                                    .criterionId(103L)
                                    .score(4)
                                    .evidence("Clear and concise communication")
                                    .build()
                    ))
                    .recommendation(EvaluationRecommendation.STRONG_HIRE)
                    .feedback("Outstanding candidate with deep backend engineering fundamentals")
                    .strengths("Algorithm optimization, concurrency design")
                    .weaknessesOrConcerns("Minimal cloud infra exposure")
                    .build();

            StructuredEvaluationResponse response = evaluationEngine.submitEvaluation(10L, request, 2L);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(88L);
            assertThat(response.getStatus()).isEqualTo(EvaluationStatus.SUBMITTED);
            assertThat(response.getIsLocked()).isTrue();
            assertThat(response.getRecommendation()).isEqualTo(EvaluationRecommendation.STRONG_HIRE);
            assertThat(response.getOverallScore()).isGreaterThan(BigDecimal.valueOf(4.0));

            // Verify draft cleanup
            verify(interviewEvaluationDraftRepository).deleteByInterviewIdAndInterviewerId(10L, 2L);
        }

        @Test
        @DisplayName("submitEvaluation: rejects when required criterion is missing")
        void submitEvaluation_MissingRequiredCriterion_Throws() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(interviewerUser1));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));
            when(interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(true);
            when(scorecardRepository.findById(1L)).thenReturn(Optional.of(technicalScorecard));

            EvaluationSubmitRequest request = EvaluationSubmitRequest.builder()
                    .scorecardId(1L)
                    .criterionResponses(List.of(
                            EvaluationCriterionResponseDto.builder()
                                    .criterionId(103L) // Only communication answered; required criterion 101 missing
                                    .score(4)
                                    .build()
                    ))
                    .recommendation(EvaluationRecommendation.HIRE)
                    .build();

            assertThatThrownBy(() -> evaluationEngine.submitEvaluation(10L, request, 2L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Data Structures & Algorithms")
                    .hasMessageContaining("is required and must be scored");
        }

        @Test
        @DisplayName("submitEvaluation: rejects when written evidence is below required minimum length")
        void submitEvaluation_InsufficientEvidence_Throws() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(interviewerUser1));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));
            when(interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(true);
            when(scorecardRepository.findById(1L)).thenReturn(Optional.of(technicalScorecard));

            EvaluationSubmitRequest request = EvaluationSubmitRequest.builder()
                    .scorecardId(1L)
                    .criterionResponses(List.of(
                            EvaluationCriterionResponseDto.builder()
                                    .criterionId(101L)
                                    .score(5)
                                    .evidence("Good.") // Only 5 chars, min is 20
                                    .build(),
                            EvaluationCriterionResponseDto.builder()
                                    .criterionId(103L)
                                    .score(4)
                                    .build()
                    ))
                    .recommendation(EvaluationRecommendation.HIRE)
                    .build();

            assertThatThrownBy(() -> evaluationEngine.submitEvaluation(10L, request, 2L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("requires written evidence of at least 20 characters");
        }

        @Test
        @DisplayName("submitEvaluation: duplicate submission on locked evaluation throws DuplicateResourceException")
        void submitEvaluation_Duplicate_Throws() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(interviewerUser1));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));
            when(interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(true);

            InterviewEvaluation lockedEval = InterviewEvaluation.builder()
                    .id(999L)
                    .status(EvaluationStatus.SUBMITTED)
                    .isLocked(true)
                    .build();
            when(interviewEvaluationRepository.findByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(Optional.of(lockedEval));

            EvaluationSubmitRequest request = EvaluationSubmitRequest.builder()
                    .recommendation(EvaluationRecommendation.HIRE)
                    .build();

            assertThatThrownBy(() -> evaluationEngine.submitEvaluation(10L, request, 2L))
                    .isInstanceOf(DuplicateResourceException.class)
                    .hasMessageContaining("already submitted an evaluation");
        }

        @Test
        @DisplayName("saveDraft: saves incomplete evaluation draft and remains unlocked")
        void saveDraft_Success() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(interviewerUser1));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));
            when(interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(true);
            when(interviewEvaluationRepository.findByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(Optional.empty());
            when(interviewEvaluationDraftRepository.findByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(Optional.empty());

            when(interviewEvaluationDraftRepository.save(any(InterviewEvaluationDraft.class))).thenAnswer(invocation -> {
                InterviewEvaluationDraft d = invocation.getArgument(0);
                d.setId(77L);
                return d;
            });

            EvaluationDraftRequest draftRequest = EvaluationDraftRequest.builder()
                    .scorecardId(1L)
                    .recommendation(EvaluationRecommendation.CONSIDER)
                    .feedback("Draft in progress...")
                    .criterionResponses(List.of(
                            EvaluationCriterionResponseDto.builder().criterionId(101L).score(3).build()
                    ))
                    .build();

            StructuredEvaluationResponse draftResponse = evaluationEngine.saveDraft(10L, draftRequest, 2L);

            assertThat(draftResponse).isNotNull();
            assertThat(draftResponse.getStatus()).isEqualTo(EvaluationStatus.DRAFT);
            assertThat(draftResponse.getIsLocked()).isFalse();
            assertThat(draftResponse.getFeedback()).isEqualTo("Draft in progress...");
        }
    }

    // =========================================================================
    // 3. Reopening, Revision & Version History Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Reopening, Revision & Version History Tests")
    class ReopeningAndHistoryTests {

        @Test
        @DisplayName("reopenEvaluation: authorized recruiter can reopen locked evaluation with reason")
        void reopenEvaluation_ByRecruiter_Success() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(recruiterUser));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));

            InterviewEvaluation lockedEval = InterviewEvaluation.builder()
                    .id(44L)
                    .interview(testInterview)
                    .interviewer(interviewerUser1)
                    .version(1L)
                    .status(EvaluationStatus.SUBMITTED)
                    .isLocked(true)
                    .overallScore(new BigDecimal("4.0"))
                    .recommendation(EvaluationRecommendation.HIRE)
                    .feedback("Original evaluation")
                    .submittedAt(LocalDateTime.now().minusDays(1))
                    .build();

            when(interviewEvaluationRepository.findByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(Optional.of(lockedEval));
            when(interviewEvaluationRepository.save(any(InterviewEvaluation.class))).thenAnswer(invocation -> invocation.getArgument(0));

            EvaluationReopenRequest reopenRequest = EvaluationReopenRequest.builder()
                    .reason("Candidate provided clarifying technical repository after session")
                    .build();

            StructuredEvaluationResponse response = evaluationEngine.reopenEvaluation(10L, 2L, reopenRequest, 1L);

            assertThat(response.getStatus()).isEqualTo(EvaluationStatus.REOPENED);
            assertThat(response.getIsLocked()).isFalse();
            assertThat(response.getReopenReason()).isEqualTo(reopenRequest.getReason());

            // Verify historical version archived
            ArgumentCaptor<EvaluationRevisionHistory> historyCaptor = ArgumentCaptor.forClass(EvaluationRevisionHistory.class);
            verify(evaluationRevisionHistoryRepository).save(historyCaptor.capture());
            EvaluationRevisionHistory archived = historyCaptor.getValue();
            assertThat(archived.getEvaluationId()).isEqualTo(44L);
            assertThat(archived.getVersion()).isEqualTo(1);
            assertThat(archived.getFeedback()).isEqualTo("Original evaluation");
        }

        @Test
        @DisplayName("reopenEvaluation: regular interviewer cannot reopen evaluation without privileged role")
        void reopenEvaluation_ByInterviewer_Denied() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(interviewerUser1));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));

            EvaluationReopenRequest reopenRequest = EvaluationReopenRequest.builder()
                    .reason("Interviewer trying to self-reopen without recruiter authorization")
                    .build();

            assertThatThrownBy(() -> evaluationEngine.reopenEvaluation(10L, 2L, reopenRequest, 2L))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("Only recruiters or company admins may reopen an evaluation");
        }

        @Test
        @DisplayName("reopenEvaluation: rejects reopening with blank justification reason")
        void reopenEvaluation_BlankReason_Throws() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(recruiterUser));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));

            InterviewEvaluation lockedEval = InterviewEvaluation.builder()
                    .id(44L)
                    .interview(testInterview)
                    .interviewer(interviewerUser1)
                    .status(EvaluationStatus.SUBMITTED)
                    .build();
            when(interviewEvaluationRepository.findByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(Optional.of(lockedEval));

            EvaluationReopenRequest reopenRequest = EvaluationReopenRequest.builder()
                    .reason(" ")
                    .build();

            assertThatThrownBy(() -> evaluationEngine.reopenEvaluation(10L, 2L, reopenRequest, 1L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("justification reason is mandatory");
        }
    }

    // =========================================================================
    // 4. Blind Review & Tenant Isolation Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Blind Review & Tenant Isolation Tests")
    class BlindReviewAndSecurityTests {

        @Test
        @DisplayName("blindReview: interviewer cannot view peer evaluations until own evaluation is SUBMITTED")
        void blindReview_UnsubmittedInterviewer_CannotSeePeerEvaluations() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(interviewerUser1));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));

            // Interviewer 1 has NOT submitted evaluation yet
            when(interviewEvaluationRepository.findByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(Optional.empty());

            List<StructuredEvaluationResponse> results = evaluationEngine.getEvaluationsForInterview(10L, 2L);

            // Blind review: empty peer list returned
            assertThat(results).isEmpty();
        }

        @Test
        @DisplayName("blindReview: interviewer can view peer evaluations after submitting their own scorecard")
        void blindReview_SubmittedInterviewer_CanSeePeerEvaluations() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(interviewerUser1));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));

            InterviewEvaluation myEval = InterviewEvaluation.builder()
                    .id(101L)
                    .interview(testInterview)
                    .interviewer(interviewerUser1)
                    .status(EvaluationStatus.SUBMITTED)
                    .isLocked(true)
                    .build();

            InterviewEvaluation peerEval = InterviewEvaluation.builder()
                    .id(102L)
                    .interview(testInterview)
                    .interviewer(interviewerUser2)
                    .status(EvaluationStatus.SUBMITTED)
                    .isLocked(true)
                    .build();

            when(interviewEvaluationRepository.findByInterviewIdAndInterviewerId(10L, 2L)).thenReturn(Optional.of(myEval));
            when(interviewEvaluationRepository.findByInterviewId(10L)).thenReturn(List.of(myEval, peerEval));

            List<StructuredEvaluationResponse> results = evaluationEngine.getEvaluationsForInterview(10L, 2L);

            assertThat(results).hasSize(2);
        }

        @Test
        @DisplayName("tenantSecurity: candidate is forbidden from accessing internal evaluation scorecards")
        void candidate_ForbiddenFromAccessingEvaluations() {
            when(userRepository.findById(99L)).thenReturn(Optional.of(candidateUser));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));

            assertThatThrownBy(() -> evaluationEngine.getMyEvaluation(10L, 99L))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("Candidates cannot access evaluation features");
        }

        @Test
        @DisplayName("tenantSecurity: user from different company cannot access interview evaluations")
        void tenantIsolation_CrossCompanyAccessDenied() {
            User otherCompanyRecruiter = User.builder()
                    .id(888L)
                    .email("other@competitor.com")
                    .role(Role.RECRUITER)
                    .companyMembers(Collections.emptyList())
                    .build();

            when(userRepository.findById(888L)).thenReturn(Optional.of(otherCompanyRecruiter));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));

            assertThatThrownBy(() -> evaluationEngine.getEvaluationCompleteness(10L, 888L))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("Not authorized to access interview evaluations for this company");
        }
    }

    // =========================================================================
    // 5. Module 24 Hiring Decision Contract & Completeness Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Module 24 Hiring Decision Contract & Completeness Tests")
    class Module24ContractTests {

        @Test
        @DisplayName("getEvaluationCompleteness: correctly tracks assigned vs submitted evaluators")
        void evaluationCompleteness_CalculatesAccurately() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(recruiterUser));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));

            InterviewAssignment a1 = InterviewAssignment.builder().interviewId(10L).interviewerId(2L).interviewer(interviewerUser1).status(AssignmentStatus.ASSIGNED).build();
            InterviewAssignment a2 = InterviewAssignment.builder().interviewId(10L).interviewerId(3L).interviewer(interviewerUser2).status(AssignmentStatus.ASSIGNED).build();
            when(interviewAssignmentRepository.findByInterviewId(10L)).thenReturn(List.of(a1, a2));

            // Only interviewer 1 submitted
            InterviewEvaluation eval1 = InterviewEvaluation.builder().interviewer(interviewerUser1).status(EvaluationStatus.SUBMITTED).build();
            when(interviewEvaluationRepository.findByInterviewId(10L)).thenReturn(List.of(eval1));

            EvaluationCompletenessResponse completeness = evaluationEngine.getEvaluationCompleteness(10L, 1L);

            assertThat(completeness.getCompletenessStatus()).isEqualTo(EvaluationCompletenessStatus.PARTIALLY_EVALUATED);
            assertThat(completeness.getIsComplete()).isFalse();
            assertThat(completeness.getAssignedCount()).isEqualTo(2);
            assertThat(completeness.getSubmittedCount()).isEqualTo(1);
            assertThat(completeness.getOutstandingInterviewerIds()).containsExactly(3L);
        }

        @Test
        @DisplayName("getEvaluationSummaryForHiringDecision: calculates aggregate score and consensus recommendation")
        void module24Summary_CalculatesConsensusAndAggregateScore() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(recruiterUser));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(testInterview));

            InterviewAssignment a1 = InterviewAssignment.builder().interviewId(10L).interviewerId(2L).interviewer(interviewerUser1).status(AssignmentStatus.ASSIGNED).build();
            InterviewAssignment a2 = InterviewAssignment.builder().interviewId(10L).interviewerId(3L).interviewer(interviewerUser2).status(AssignmentStatus.ASSIGNED).build();
            when(interviewAssignmentRepository.findByInterviewId(10L)).thenReturn(List.of(a1, a2));

            InterviewEvaluation eval1 = InterviewEvaluation.builder()
                    .id(101L)
                    .interview(testInterview)
                    .interviewer(interviewerUser1)
                    .status(EvaluationStatus.SUBMITTED)
                    .overallScore(new BigDecimal("4.5"))
                    .recommendation(EvaluationRecommendation.STRONG_HIRE)
                    .build();

            InterviewEvaluation eval2 = InterviewEvaluation.builder()
                    .id(102L)
                    .interview(testInterview)
                    .interviewer(interviewerUser2)
                    .status(EvaluationStatus.SUBMITTED)
                    .overallScore(new BigDecimal("3.5"))
                    .recommendation(EvaluationRecommendation.HIRE)
                    .build();

            when(interviewEvaluationRepository.findByInterviewId(10L)).thenReturn(List.of(eval1, eval2));

            EvaluationSummaryContract summary = evaluationEngine.getEvaluationSummaryForHiringDecision(10L, 1L);

            assertThat(summary).isNotNull();
            assertThat(summary.getCompletenessStatus()).isEqualTo(EvaluationCompletenessStatus.FULLY_EVALUATED);
            assertThat(summary.getIsComplete()).isTrue();
            assertThat(summary.getAggregateScore()).isEqualTo(new BigDecimal("4.0"));
            assertThat(summary.getConsensusRecommendation()).isEqualTo(EvaluationRecommendation.HIRE);
            assertThat(summary.getSubmittedEvaluations()).hasSize(2);
            assertThat(summary.getIsLockedForHiringDecision()).isTrue();
        }
    }
}

package com.hyrrapp.modules.recruitment.calibration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.evaluation.entity.ScorecardCriterion;
import com.hyrrapp.modules.evaluation.repository.ScorecardCriterionRepository;
import com.hyrrapp.modules.evaluation.repository.ScorecardRepository;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationDraftRepository;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.calibration.dto.*;
import com.hyrrapp.modules.recruitment.calibration.entity.*;
import com.hyrrapp.modules.recruitment.calibration.enums.*;
import com.hyrrapp.modules.recruitment.calibration.repository.*;
import com.hyrrapp.modules.recruitment.calibration.service.HiringCalibrationServiceImpl;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionDto;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionRequest;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionType;
import com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.service.HiringDecisionEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HiringCalibrationTest {

    @Mock
    private HiringCalibrationWorkspaceRepository workspaceRepository;
    @Mock
    private CalibrationDiscussionTopicRepository topicRepository;
    @Mock
    private CalibrationDiscussionCommentRepository commentRepository;
    @Mock
    private CalibrationActionItemRepository actionItemRepository;
    @Mock
    private CalibrationConsensusHistoryRepository historyRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private InterviewEvaluationRepository interviewEvaluationRepository;
    @Mock
    private InterviewEvaluationDraftRepository interviewEvaluationDraftRepository;
    @Mock
    private ScorecardRepository scorecardRepository;
    @Mock
    private ScorecardCriterionRepository scorecardCriterionRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private HiringDecisionRepository hiringDecisionRepository;
    @Mock
    private HiringDecisionEngine hiringDecisionEngine;
    @Mock
    private FairHiringService fairHiringService;
    @Mock
    private FeatureEntitlementMatrixService featureEntitlementMatrixService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private HiringCalibrationServiceImpl calibrationService;

    private User callerUser;
    private JobApplication testApp;
    private HiringCalibrationWorkspace testWorkspace;

    @BeforeEach
    void setUp() {
        callerUser = User.builder()
                .id(10L)
                .email("lead.recruiter@company.com")
                .firstName("Sarah")
                .lastName("Connor")
                .role(Role.RECRUITER)
                .build();

        testApp = JobApplication.builder()
                .id(100L)
                .companyId(1L)
                .jobId(50L)
                .jobTitle("Principal Distributed Systems Engineer")
                .candidateNameSnapshot("Alex Mercer")
                .candidateEmailSnapshot("alex.mercer@example.com")
                .build();

        testWorkspace = HiringCalibrationWorkspace.builder()
                .id(500L)
                .companyId(1L)
                .applicationId(100L)
                .jobId(50L)
                .consensusStatus(ConsensusStatus.PENDING_REVIEWS)
                .decisionReadinessStatus(DecisionReadinessStatus.NOT_READY)
                .build();

        lenient().when(featureEntitlementMatrixService.evaluateAccess(any(), any(), any(), any(), any()))
                .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());
    }

    private void mockCompanyAccess(Long companyId, Long userId, CompanyRole role) {
        CompanyMember member = CompanyMember.builder()
                .id(1L)
                .companyId(companyId)
                .userId(userId)
                .role(role)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByUserIdAndCompanyId(userId, companyId))
                .thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("Should auto-create calibration workspace if one does not exist for application")
    void testGetOrCreateWorkspace_AutoCreation() {
        mockCompanyAccess(1L, 10L, CompanyRole.RECRUITER);

        when(jobApplicationRepository.findByIdAndCompanyId(100L, 1L))
                .thenReturn(Optional.of(testApp));
        when(workspaceRepository.findByCompanyIdAndApplicationId(1L, 100L))
                .thenReturn(Optional.empty());
        when(workspaceRepository.save(any(HiringCalibrationWorkspace.class)))
                .thenAnswer(inv -> {
                    HiringCalibrationWorkspace ws = inv.getArgument(0);
                    ws.setId(500L);
                    return ws;
                });
        when(fairHiringService.isBlindScreeningActive(eq(testApp), anyString())).thenReturn(false);

        CalibrationWorkspaceDto dto = calibrationService.getOrCreateWorkspace(1L, 100L, callerUser);

        assertNotNull(dto);
        assertEquals(500L, dto.getId());
        assertEquals("Principal Distributed Systems Engineer", dto.getJobTitle());
        assertEquals("Alex Mercer", dto.getCandidateName());
        assertFalse(dto.isCandidateAnonymized());
        assertEquals("PENDING_REVIEWS", dto.getConsensusStatus());

        verify(workspaceRepository).save(any(HiringCalibrationWorkspace.class));
    }

    @Test
    @DisplayName("Should mask candidate personal identity when Fair Hiring Blind Screening is active")
    void testGetOrCreateWorkspace_BlindScreeningActive() {
        mockCompanyAccess(1L, 10L, CompanyRole.RECRUITER);

        when(jobApplicationRepository.findByIdAndCompanyId(100L, 1L))
                .thenReturn(Optional.of(testApp));
        when(workspaceRepository.findByCompanyIdAndApplicationId(1L, 100L))
                .thenReturn(Optional.of(testWorkspace));
        when(fairHiringService.isBlindScreeningActive(eq(testApp), anyString())).thenReturn(true);

        CalibrationWorkspaceDto dto = calibrationService.getOrCreateWorkspace(1L, 100L, callerUser);

        assertNotNull(dto);
        assertTrue(dto.isCandidateAnonymized());
        assertTrue(dto.getCandidateName().contains("Blind Screening Active"));
        assertFalse(dto.getCandidateName().contains("Alex Mercer"));
    }

    @Test
    @DisplayName("Should reject access when user has no company membership (Tenant Isolation)")
    void testWorkspaceAccess_Unauthorized() {
        when(companyMemberRepository.findByUserIdAndCompanyId(10L, 1L))
                .thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () -> {
            calibrationService.getOrCreateWorkspace(1L, 100L, callerUser);
        });
    }

    @Test
    @DisplayName("Should track reviewer progress correctly based on interview evaluations")
    void testGetReviewerProgress() {
        mockCompanyAccess(1L, 10L, CompanyRole.HIRING_MANAGER);
        when(workspaceRepository.findByIdAndCompanyId(500L, 1L))
                .thenReturn(Optional.of(testWorkspace));

        User reviewer1 = User.builder().id(11L).firstName("Linus").lastName("Torvalds").build();
        User reviewer2 = User.builder().id(12L).firstName("James").lastName("Gosling").build();

        Interview interview1 = Interview.builder()
                .id(201L)
                .applicationId(100L)
                .round(InterviewRound.TECHNICAL)
                .interviewer(reviewer1)
                .interviewTitle("System Architecture Round")
                .build();
        Interview interview2 = Interview.builder()
                .id(202L)
                .applicationId(100L)
                .round(InterviewRound.TECHNICAL)
                .interviewer(reviewer2)
                .interviewTitle("Coding Round")
                .build();

        when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(100L))
                .thenReturn(List.of(interview1, interview2));

        InterviewEvaluation eval1 = InterviewEvaluation.builder()
                .id(301L)
                .interview(interview1)
                .interviewer(reviewer1)
                .overallScore(BigDecimal.valueOf(4.5))
                .recommendation(EvaluationRecommendation.STRONG_HIRE)
                .build();
        when(interviewEvaluationRepository.findByInterviewId(201L)).thenReturn(List.of(eval1));
        when(interviewEvaluationRepository.findByInterviewId(202L)).thenReturn(Collections.emptyList());

        List<ReviewerProgressDto> progress = calibrationService.getReviewerProgress(1L, 500L, callerUser);

        assertEquals(2, progress.size());
        assertEquals("COMPLETED", progress.get(0).getState());
        assertEquals("STRONG_HIRE", progress.get(0).getRecommendation());
        assertEquals(BigDecimal.valueOf(4.5), progress.get(0).getOverallScore());

        assertEquals("NOT_STARTED", progress.get(1).getState());
        assertNull(progress.get(1).getRecommendation());
    }

    @Test
    @DisplayName("Should build scorecard comparison matrix and detect material scoring disparities (Zero-AI)")
    void testGetEvaluationComparisonMatrix_WithDisparityDetection() {
        mockCompanyAccess(1L, 10L, CompanyRole.RECRUITER);
        when(workspaceRepository.findByIdAndCompanyId(500L, 1L))
                .thenReturn(Optional.of(testWorkspace));

        User reviewer1 = User.builder().id(11L).firstName("Alice").build();
        User reviewer2 = User.builder().id(12L).firstName("Bob").build();

        Interview interview1 = Interview.builder().id(201L).applicationId(100L).interviewer(reviewer1).interviewTitle("Round 1").build();
        Interview interview2 = Interview.builder().id(202L).applicationId(100L).interviewer(reviewer2).interviewTitle("Round 2").build();
        when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(100L))
                .thenReturn(List.of(interview1, interview2));

        ScorecardCriterion crit1 = ScorecardCriterion.builder()
                .id(1L)
                .name("System Design")
                .ratingScaleMin(1)
                .ratingScaleMax(5)
                .requiresWrittenEvidence(false)
                .build();
        ScorecardCriterion crit2 = ScorecardCriterion.builder()
                .id(2L)
                .name("Technical Competency")
                .ratingScaleMin(1)
                .ratingScaleMax(5)
                .requiresWrittenEvidence(false)
                .build();

        when(scorecardCriterionRepository.findByScorecardIdOrderBySequenceOrderAsc(10L))
                .thenReturn(List.of(crit1, crit2));

        // Round 1 evaluation: System Design = 5, Technical = 5
        InterviewEvaluation eval1 = InterviewEvaluation.builder()
                .id(301L)
                .interview(interview1)
                .interviewer(reviewer1)
                .scorecardId(10L)
                .technicalScore(5)
                .overallScore(BigDecimal.valueOf(5.0))
                .recommendation(EvaluationRecommendation.STRONG_HIRE)
                .criterionResponsesJson("[{\"criterionId\":1,\"score\":5},{\"criterionId\":2,\"score\":5}]")
                .build();

        // Round 2 evaluation: System Design = 2 (Disparity 3 pts), Technical = 5 (Agreement)
        InterviewEvaluation eval2 = InterviewEvaluation.builder()
                .id(302L)
                .interview(interview2)
                .interviewer(reviewer2)
                .scorecardId(10L)
                .technicalScore(2)
                .overallScore(BigDecimal.valueOf(2.5))
                .recommendation(EvaluationRecommendation.NO_HIRE)
                .criterionResponsesJson("[{\"criterionId\":1,\"score\":2},{\"criterionId\":2,\"score\":5}]")
                .build();

        when(interviewEvaluationRepository.findByInterviewId(201L)).thenReturn(List.of(eval1));
        when(interviewEvaluationRepository.findByInterviewId(202L)).thenReturn(List.of(eval2));

        EvaluationComparisonMatrixDto matrix = calibrationService.getEvaluationComparisonMatrix(1L, 500L, callerUser);

        assertNotNull(matrix);
        assertEquals(1, matrix.getMaterialDisagreementsCount());
        assertEquals(1, matrix.getAgreementsCount());

        // Check System Design criterion
        ScorecardCriterionComparisonDto sysDesign = matrix.getCriteria().stream()
                .filter(c -> "System Design".equals(c.getCriterionName()))
                .findFirst().orElseThrow();
        assertEquals("MATERIAL_DISAGREEMENT", sysDesign.getVerdict());

        // Check Technical criterion
        ScorecardCriterionComparisonDto tech = matrix.getCriteria().stream()
                .filter(c -> "Technical Competency".equals(c.getCriterionName()))
                .findFirst().orElseThrow();
        assertEquals("AGREEMENT", tech.getVerdict());
    }

    @Test
    @DisplayName("Should create discussion topics and nested comments with agreement stances")
    void testDiscussionTopicsAndComments() {
        mockCompanyAccess(1L, 10L, CompanyRole.RECRUITER);
        when(workspaceRepository.findByIdAndCompanyId(500L, 1L))
                .thenReturn(Optional.of(testWorkspace));

        CreateTopicRequest topicReq = CreateTopicRequest.builder()
                .topicType(DiscussionTopicType.EVALUATION_DISPARITY)
                .title("Reconcile System Design Disparity")
                .description("Alice rated 5.0 while Bob rated 2.0 on concurrency.")
                .build();

        when(topicRepository.save(any(CalibrationDiscussionTopic.class)))
                .thenAnswer(inv -> {
                    CalibrationDiscussionTopic t = inv.getArgument(0);
                    t.setId(701L);
                    return t;
                });

        DiscussionTopicDto topicDto = calibrationService.createDiscussionTopic(1L, 500L, topicReq, callerUser);
        assertNotNull(topicDto);
        assertEquals("Reconcile System Design Disparity", topicDto.getTitle());
        assertEquals("OPEN", topicDto.getStatus());

        // Add Comment
        when(topicRepository.findByIdAndCompanyId(701L, 1L))
                .thenReturn(Optional.of(CalibrationDiscussionTopic.builder().id(701L).workspace(testWorkspace).companyId(1L).status(DiscussionTopicStatus.OPEN).build()));

        AddCommentRequest commentReq = AddCommentRequest.builder()
                .commentText("In Round 2, the candidate was unfamiliar with raft consensus.")
                .agreementFlag(CommentAgreement.DISAGREE)
                .build();

        when(commentRepository.save(any(CalibrationDiscussionComment.class)))
                .thenAnswer(inv -> {
                    CalibrationDiscussionComment c = inv.getArgument(0);
                    c.setId(801L);
                    return c;
                });

        DiscussionCommentDto commentDto = calibrationService.addComment(1L, 701L, commentReq, callerUser);
        assertNotNull(commentDto);
        assertEquals("DISAGREE", commentDto.getAgreementFlag());
        assertEquals(801L, commentDto.getId());
    }

    @Test
    @DisplayName("Should assign, track, and resolve calibration action items")
    void testActionItemLifecycle() {
        mockCompanyAccess(1L, 10L, CompanyRole.HIRING_MANAGER);
        when(workspaceRepository.findByIdAndCompanyId(500L, 1L))
                .thenReturn(Optional.of(testWorkspace));

        CreateActionItemRequest req = CreateActionItemRequest.builder()
                .title("Conduct reference check with past engineering manager")
                .assignedToUserId(10L)
                .build();

        CalibrationActionItem item = CalibrationActionItem.builder()
                .id(901L)
                .workspace(testWorkspace)
                .companyId(1L)
                .title(req.getTitle())
                .status(ActionItemStatus.PENDING)
                .build();

        when(actionItemRepository.save(any(CalibrationActionItem.class))).thenReturn(item);

        ActionItemDto created = calibrationService.createActionItem(1L, 500L, req, callerUser);
        assertEquals("PENDING", created.getStatus());

        // Resolve action item
        when(actionItemRepository.findByIdAndCompanyId(901L, 1L)).thenReturn(Optional.of(item));
        ResolveActionItemRequest resolveReq = ResolveActionItemRequest.builder()
                .resolutionNotes("Reference confirmed strong technical execution and team collaboration.")
                .build();

        ActionItemDto resolved = calibrationService.resolveActionItem(1L, 901L, resolveReq, callerUser);
        assertEquals("RESOLVED", resolved.getStatus());
        assertEquals("Reference confirmed strong technical execution and team collaboration.", resolved.getResolutionNotes());
    }

    @Test
    @DisplayName("Should record calibration consensus and capture immutable revision history snapshot")
    void testRecordConsensus() {
        mockCompanyAccess(1L, 10L, CompanyRole.COMPANY_ADMIN);
        when(workspaceRepository.findByIdAndCompanyId(500L, 1L))
                .thenReturn(Optional.of(testWorkspace));
        when(jobApplicationRepository.findByIdAndCompanyId(100L, 1L))
                .thenReturn(Optional.of(testApp));

        RecordConsensusRequest req = RecordConsensusRequest.builder()
                .consensusStatus(ConsensusStatus.CONSENSUS_REACHED)
                .consensusOutcome(ConsensusOutcome.HIRE)
                .rationale("Panel agreed candidate has exceptional core skills; system design concerns mitigated by level placement.")
                .build();

        when(workspaceRepository.save(any(HiringCalibrationWorkspace.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CalibrationWorkspaceDto wsDto = calibrationService.recordConsensus(1L, 500L, req, callerUser);

        assertEquals("HIRE", wsDto.getConsensusOutcome());
        assertEquals("CONSENSUS_REACHED", wsDto.getConsensusStatus());
        assertEquals(req.getRationale(), wsDto.getConsensusRationale());

        verify(historyRepository).save(argThat(hist ->
                "CONSENSUS_REACHED".equals(hist.getNewStatus()) &&
                "HIRE".equals(hist.getConsensusOutcome()) &&
                hist.getRationale().contains("Panel agreed")
        ));
    }

    @Test
    @DisplayName("Should block decision readiness when interview scorecards or action items are pending")
    void testDecisionReadiness_BlockedByUnresolvedItems() {
        mockCompanyAccess(1L, 10L, CompanyRole.RECRUITER);
        when(workspaceRepository.findByIdAndCompanyId(500L, 1L))
                .thenReturn(Optional.of(testWorkspace));

        Interview interview1 = Interview.builder().id(201L).applicationId(100L).round(InterviewRound.TECHNICAL).build();
        when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(100L))
                .thenReturn(List.of(interview1));
        when(interviewEvaluationRepository.findByInterviewId(201L)).thenReturn(Collections.emptyList());

        when(actionItemRepository.countByWorkspaceIdAndStatus(500L, ActionItemStatus.PENDING)).thenReturn(1L);
        when(topicRepository.countByWorkspaceIdAndStatus(500L, DiscussionTopicStatus.OPEN)).thenReturn(1L);

        DecisionReadinessDto readiness = calibrationService.validateDecisionReadiness(1L, 500L, callerUser);

        assertFalse(readiness.isReadyForDecision());
        assertEquals("NOT_READY", readiness.getStatus());
        assertTrue(readiness.getBlockers().stream().anyMatch(b -> b.contains("Missing evaluation")));
        assertTrue(readiness.getBlockers().stream().anyMatch(b -> b.contains("unresolved action items")));
        assertTrue(readiness.getBlockers().stream().anyMatch(b -> b.contains("discussion topics remain open")));
        assertTrue(readiness.getBlockers().stream().anyMatch(b -> b.contains("Team consensus has not been recorded")));
    }

    @Test
    @DisplayName("Should allow decision readiness and delegate formal hiring decision to Module 24")
    void testSubmitOfficialDecision_Success() {
        mockCompanyAccess(1L, 10L, CompanyRole.COMPANY_OWNER);

        testWorkspace.setConsensusStatus(ConsensusStatus.CONSENSUS_REACHED);
        testWorkspace.setConsensusOutcome(ConsensusOutcome.HIRE);
        testWorkspace.setConsensusRationale("Panel aligned on Hire.");
        when(workspaceRepository.findByIdAndCompanyId(500L, 1L))
                .thenReturn(Optional.of(testWorkspace));

        // 1 interview, 1 evaluation
        Interview interview1 = Interview.builder().id(201L).applicationId(100L).round(InterviewRound.TECHNICAL).build();
        when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(100L))
                .thenReturn(List.of(interview1));
        when(interviewEvaluationRepository.findByInterviewId(201L))
                .thenReturn(List.of(InterviewEvaluation.builder().id(301L).build()));

        when(actionItemRepository.countByWorkspaceIdAndStatus(500L, ActionItemStatus.PENDING)).thenReturn(0L);
        when(topicRepository.countByWorkspaceIdAndStatus(500L, DiscussionTopicStatus.OPEN)).thenReturn(0L);

        HiringDecisionDto createdDecision = HiringDecisionDto.builder()
                .id(888L)
                .applicationId(100L)
                .decision(HiringDecisionStatus.APPROVED)
                .build();

        HiringDecisionRequest req = HiringDecisionRequest.builder()
                .applicationId(100L)
                .decision(HiringDecisionStatus.APPROVED)
                .decisionType(HiringDecisionType.HIRE)
                .rationale("Consensus Decision from Calibration Workspace")
                .build();

        when(hiringDecisionEngine.submitDecision(eq(1L), any(HiringDecisionRequest.class), eq(callerUser.getEmail())))
                .thenReturn(createdDecision);

        HiringDecisionDto result = calibrationService.initiateOfficialDecision(1L, 500L, req, callerUser);

        assertNotNull(result);
        assertEquals(888L, result.getId());
        assertEquals(HiringDecisionStatus.APPROVED, result.getDecision());

        verify(hiringDecisionEngine).submitDecision(eq(1L), argThat(r ->
                r.getApplicationId().equals(100L) &&
                r.getDecision() == HiringDecisionStatus.APPROVED
        ), eq(callerUser.getEmail()));
    }
}

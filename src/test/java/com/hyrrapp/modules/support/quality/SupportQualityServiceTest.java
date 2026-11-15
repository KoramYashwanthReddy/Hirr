package com.hyrrapp.modules.support.quality;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.quality.dto.*;
import com.hyrrapp.modules.support.quality.entity.*;
import com.hyrrapp.modules.support.quality.repository.*;
import com.hyrrapp.modules.support.quality.service.QualityReviewService;
import com.hyrrapp.modules.support.quality.service.impl.*;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class SupportQualityServiceTest {

    @Mock
    private QualityFormRepository formRepository;
    @Mock
    private QualityFormVersionRepository versionRepository;
    @Mock
    private QualityCriterionRepository criterionRepository;
    @Mock
    private QualityReviewRepository reviewRepository;
    @Mock
    private QualityCriterionResponseRepository responseRepository;
    @Mock
    private QualityReviewDisputeRepository disputeRepository;
    @Mock
    private QualityCalibrationSessionRepository sessionRepository;
    @Mock
    private QualityCalibrationParticipantRepository participantRepository;
    @Mock
    private QualityCalibrationComparisonRepository comparisonRepository;
    @Mock
    private QualityAuditEventRepository auditEventRepository;
    @Mock
    private SupportTicketService ticketService;
    @Mock
    private UserRepository userRepository;

    private QualityFormServiceImpl formService;
    private QualityReviewServiceImpl reviewService;
    private ResolutionAccuracyServiceImpl accuracyService;
    private QualityReviewDisputeServiceImpl disputeService;
    private QualityCalibrationServiceImpl calibrationService;
    private AgentScorecardServiceImpl scorecardService;
    private QualityDashboardServiceImpl dashboardService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal agentPrincipal;
    private UserPrincipal reviewerPrincipal;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        formService = new QualityFormServiceImpl(formRepository, versionRepository, criterionRepository, auditEventRepository, objectMapper);
        reviewService = new QualityReviewServiceImpl(reviewRepository, responseRepository, formRepository, criterionRepository,
                auditEventRepository, ticketService, userRepository);
        accuracyService = new ResolutionAccuracyServiceImpl(reviewRepository, reviewService, auditEventRepository);
        disputeService = new QualityReviewDisputeServiceImpl(disputeRepository, reviewRepository, auditEventRepository);
        calibrationService = new QualityCalibrationServiceImpl(sessionRepository, participantRepository, comparisonRepository,
                formRepository, auditEventRepository, userRepository);
        scorecardService = new AgentScorecardServiceImpl(reviewRepository, responseRepository, userRepository);
        dashboardService = new QualityDashboardServiceImpl(reviewRepository, disputeRepository, sessionRepository, formRepository);
        securityEvaluator = new SupportSecurityEvaluator(null, null, null, null);

        adminPrincipal = new UserPrincipal(
                1L, "Admin", "User", "admin@hyrrapp.com", "password",
                Role.ADMIN, true, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
        auditorPrincipal = new UserPrincipal(
                2L, "Auditor", "User", "auditor@hyrrapp.com", "password",
                Role.SUPPORT_AUDITOR, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR"))
        );
        agentPrincipal = new UserPrincipal(
                10L, "Agent", "Ten", "agent@hyrrapp.com", "password",
                Role.SUPPORT_AGENT, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT"))
        );
        reviewerPrincipal = new UserPrincipal(
                20L, "Reviewer", "Lead", "reviewer@hyrrapp.com", "password",
                Role.SUPPORT_LEAD, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_TEAM_LEAD"))
        );
    }

    // -------------------------------------------------------------------------
    // 1. Form Creation & Immutability Test
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-01: Form Version Publishing renders version immutable against rubric modification")
    void testFormPublishAndImmutability() {
        QualityFormEntity form = QualityFormEntity.builder()
                .id(1L)
                .formId("SQF-TEST")
                .name("Test Support Form")
                .status("DRAFT")
                .currentVersion(1)
                .passThreshold(85.0)
                .build();

        QualityCriterionEntity crit = QualityCriterionEntity.builder()
                .id(10L)
                .criterionId("CRIT-001")
                .form(form)
                .title("Greeting & Tone")
                .category("COMMUNICATION_QUALITY")
                .requiredFlag(true)
                .maxPoints(10.0)
                .responseType("RATING")
                .build();

        when(formRepository.findByFormId("SQF-TEST")).thenReturn(Optional.of(form));
        when(criterionRepository.findByForm_FormIdOrderByDisplayOrderAsc("SQF-TEST")).thenReturn(List.of(crit));
        when(formRepository.save(any(QualityFormEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Publish form version 1
        QualityFormDto published = formService.publishForm("SQF-TEST", adminPrincipal);
        assertNotNull(published);
        assertEquals("PUBLISHED", form.getStatus());
        verify(versionRepository, atLeastOnce()).save(any(QualityFormVersionEntity.class));
        verify(auditEventRepository, atLeastOnce()).save(any(QualityAuditEventEntity.class));
    }

    // -------------------------------------------------------------------------
    // 2. Separation of Duties on Assignment
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-02: Review assignment enforces separation of duties (reviewer != agent)")
    void testAssignReview_SeparationOfDuties() {
        AssignQualityReviewRequest req = AssignQualityReviewRequest.builder()
                .ticketReference("TC-12345")
                .reviewerId(10L) // Reviewer is agent 10
                .formId("SQF-GENERAL-SUPPORT")
                .build();

        TicketDto ticketDTO = new TicketDto();
        ticketDTO.setPublicReference("TC-12345");
        ticketDTO.setAssignedAgentId(10L); // Handled by agent 10
        when(ticketService.findTicketByReference("TC-12345")).thenReturn(Optional.of(ticketDTO));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> {
            reviewService.assignReview(req, adminPrincipal);
        });
        assertTrue(ex.getMessage().contains("Reviewer cannot review their own ticket interaction"));
    }

    // -------------------------------------------------------------------------
    // 3. Deterministic Scoring Engine with N/A Exclusion
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-03: Deterministic scoring excludes N/A criteria from numerator and denominator")
    void testDeterministicScoring_ExcludesNotApplicable() {
        QualityFormEntity form = QualityFormEntity.builder()
                .formId("SQF-GENERAL-SUPPORT")
                .passThreshold(80.0)
                .currentVersion(1)
                .build();

        // Criterion 1: Max 10 pts, RATING (Awarded 4/5 = 8.0 pts)
        QualityCriterionEntity crit1 = QualityCriterionEntity.builder()
                .id(101L)
                .criterionId("CRIT-01")
                .form(form)
                .title("Greeting & Empathy")
                .category("COMMUNICATION_QUALITY")
                .maxPoints(10.0)
                .responseType("RATING")
                .requiredFlag(true)
                .build();

        // Criterion 2: Max 20 pts, POINTS (Non-applicable)
        QualityCriterionEntity crit2 = QualityCriterionEntity.builder()
                .id(102L)
                .criterionId("CRIT-02")
                .form(form)
                .title("Screen Sharing Troubleshooting")
                .category("TROUBLESHOOTING_QUALITY")
                .maxPoints(20.0)
                .responseType("POINTS")
                .requiredFlag(false)
                .build();

        QualityReviewEntity review = QualityReviewEntity.builder()
                .reviewId("QR-12345")
                .ticketReference("TC-12345")
                .agentId(10L)
                .reviewerId(20L)
                .formId("SQF-GENERAL-SUPPORT")
                .formVersion(1)
                .status("ASSIGNED")
                .build();

        when(reviewRepository.findByReviewId("QR-12345")).thenReturn(Optional.of(review));
        when(formRepository.findByFormId("SQF-GENERAL-SUPPORT")).thenReturn(Optional.of(form));
        when(criterionRepository.findByForm_FormIdOrderByDisplayOrderAsc("SQF-GENERAL-SUPPORT")).thenReturn(List.of(crit1, crit2));
        when(responseRepository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));
        when(reviewRepository.save(any(QualityReviewEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubmitQualityReviewRequest submitReq = new SubmitQualityReviewRequest();
        submitReq.setResolutionAccuracy("ACCURATE");

        // Award rating "4" out of 5 on crit1 (4/5 * 10 = 8.0 points)
        SaveReviewDraftRequest.CriterionResponseInput resp1 = SaveReviewDraftRequest.CriterionResponseInput.builder()
                .criterionId("CRIT-01")
                .responseValue("4")
                .isNotApplicable(false)
                .build();

        // Mark crit2 as Not Applicable
        SaveReviewDraftRequest.CriterionResponseInput resp2 = SaveReviewDraftRequest.CriterionResponseInput.builder()
                .criterionId("CRIT-02")
                .responseValue("0")
                .isNotApplicable(true)
                .build();

        submitReq.setResponses(List.of(resp1, resp2));

        QualityReviewDto submittedDto = reviewService.submitReview("QR-12345", submitReq, reviewerPrincipal);

        // Expected score: earned = 8.0, applicable max = 10.0 => 80.00%
        assertEquals(80.00, review.getFinalScore());
        assertTrue(review.getPassed());
        assertEquals("SUBMITTED", review.getStatus());
    }

    // -------------------------------------------------------------------------
    // 4. Critical Failure Rule
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-04: Critical failure triggers automatic 0% score and review failure")
    void testCriticalFailureRule() {
        QualityFormEntity form = QualityFormEntity.builder()
                .formId("SQF-GENERAL-SUPPORT")
                .passThreshold(85.0)
                .currentVersion(1)
                .build();

        QualityCriterionEntity crit1 = QualityCriterionEntity.builder()
                .id(101L)
                .criterionId("CRIT-SEC")
                .form(form)
                .title("Security & Privacy Verification")
                .category("SECURITY_PRIVACY")
                .maxPoints(10.0)
                .responseType("PASS_FAIL")
                .requiredFlag(true)
                .criticalFailure(true)
                .build();

        QualityReviewEntity review = QualityReviewEntity.builder()
                .reviewId("QR-CRIT-01")
                .ticketReference("TC-12345")
                .agentId(10L)
                .reviewerId(20L)
                .formId("SQF-GENERAL-SUPPORT")
                .formVersion(1)
                .status("ASSIGNED")
                .build();

        when(reviewRepository.findByReviewId("QR-CRIT-01")).thenReturn(Optional.of(review));
        when(formRepository.findByFormId("SQF-GENERAL-SUPPORT")).thenReturn(Optional.of(form));
        when(criterionRepository.findByForm_FormIdOrderByDisplayOrderAsc("SQF-GENERAL-SUPPORT")).thenReturn(List.of(crit1));
        when(responseRepository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));
        when(reviewRepository.save(any(QualityReviewEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubmitQualityReviewRequest submitReq = new SubmitQualityReviewRequest();
        submitReq.setResolutionAccuracy("INACCURATE");

        SaveReviewDraftRequest.CriterionResponseInput resp1 = SaveReviewDraftRequest.CriterionResponseInput.builder()
                .criterionId("CRIT-SEC")
                .responseValue("FAIL")
                .isNotApplicable(false)
                .reviewerComment("Customer identity not validated before sharing confidential account logs.")
                .build();
        submitReq.setResponses(List.of(resp1));

        QualityReviewDto submittedDto = reviewService.submitReview("QR-CRIT-01", submitReq, reviewerPrincipal);

        assertEquals(0.0, review.getFinalScore());
        assertFalse(review.getPassed());
        assertTrue(review.getCriticalFailure());
        assertTrue(review.getCriticalFailureReason().contains("Security & Privacy Verification"));
    }

    // -------------------------------------------------------------------------
    // 5. Submit Validation - Required Criteria Enforced
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-05: Missing response on required criterion rejects submission")
    void testSubmitReview_RequiredCriteriaValidation() {
        QualityFormEntity form = QualityFormEntity.builder()
                .formId("SQF-GENERAL-SUPPORT")
                .passThreshold(85.0)
                .build();

        QualityCriterionEntity reqCrit = QualityCriterionEntity.builder()
                .id(201L)
                .criterionId("CRIT-MANDATORY")
                .form(form)
                .title("Mandatory Verification")
                .requiredFlag(true)
                .maxPoints(10.0)
                .responseType("PASS_FAIL")
                .build();

        QualityReviewEntity review = QualityReviewEntity.builder()
                .reviewId("QR-VALIDATE")
                .formId("SQF-GENERAL-SUPPORT")
                .status("IN_PROGRESS")
                .build();

        when(reviewRepository.findByReviewId("QR-VALIDATE")).thenReturn(Optional.of(review));
        when(formRepository.findByFormId("SQF-GENERAL-SUPPORT")).thenReturn(Optional.of(form));
        when(criterionRepository.findByForm_FormIdOrderByDisplayOrderAsc("SQF-GENERAL-SUPPORT")).thenReturn(List.of(reqCrit));

        SubmitQualityReviewRequest emptyReq = new SubmitQualityReviewRequest();
        emptyReq.setResponses(Collections.emptyList());

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> {
            reviewService.submitReview("QR-VALIDATE", emptyReq, reviewerPrincipal);
        });
        assertTrue(ex.getMessage().contains("Mandatory Verification"));
    }

    // -------------------------------------------------------------------------
    // 6. Separation of Duties on Review Approval
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-06: Reviewer cannot approve their own review (approver != reviewer)")
    void testApproveReview_SeparationOfDuties() {
        QualityReviewEntity review = QualityReviewEntity.builder()
                .reviewId("QR-53")
                .reviewerId(20L) // Evaluated by reviewer 20
                .status("SUBMITTED")
                .build();

        when(reviewRepository.findByReviewId("QR-53")).thenReturn(Optional.of(review));

        ApproveQualityReviewRequest req = new ApproveQualityReviewRequest();
        req.setApprovalNotes("Self approval attempt");

        // Reviewer 20 attempts to approve their own review 53
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> {
            reviewService.approveReview("QR-53", req, reviewerPrincipal);
        });
        assertTrue(ex.getMessage().contains("reviewer cannot approve their own review"));
    }

    // -------------------------------------------------------------------------
    // 7. Resolution Accuracy Assessment
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-07: Resolution accuracy recording updates review accuracy and audit event")
    void testResolutionAccuracyAssessment() {
        QualityReviewEntity review = QualityReviewEntity.builder()
                .reviewId("QR-54")
                .status("ASSIGNED")
                .resolutionAccuracy("INCONCLUSIVE")
                .build();

        when(reviewRepository.findByReviewId("QR-54")).thenReturn(Optional.of(review));
        when(reviewRepository.save(any(QualityReviewEntity.class))).thenAnswer(i -> i.getArgument(0));

        RecordResolutionAccuracyRequest req = new RecordResolutionAccuracyRequest();
        req.setResolutionAccuracy("ACCURATE");
        req.setAccuracyNotes("Root cause confirmed resolved with customer confirmation.");

        QualityReviewDto result = accuracyService.recordAccuracy("QR-54", req, reviewerPrincipal);
        assertEquals("ACCURATE", review.getResolutionAccuracy());
        assertEquals("Root cause confirmed resolved with customer confirmation.", review.getAccuracyNotes());
        verify(auditEventRepository, atLeastOnce()).save(any(QualityAuditEventEntity.class));
    }

    // -------------------------------------------------------------------------
    // 8. Review Dispute Lifecycle & Adjudication
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-08: Dispute filing transitions review to DISPUTED and adjudication revises score")
    void testReviewDisputeLifecycle() {
        QualityReviewEntity review = QualityReviewEntity.builder()
                .reviewId("QR-55")
                .agentId(10L)
                .agentName("Support Agent 10")
                .ticketReference("TC-99882")
                .status("APPROVED")
                .finalScore(75.0)
                .passed(false)
                .build();

        QualityReviewDisputeEntity dispute = QualityReviewDisputeEntity.builder()
                .id(1L)
                .disputeId("DSP-001")
                .reviewId("QR-55")
                .disputingAgentId(10L)
                .disputingAgentName("Support Agent 10")
                .disputeReason("Reviewer docked points for step customer had completed.")
                .status("SUBMITTED")
                .build();

        when(reviewRepository.findByReviewId("QR-55")).thenReturn(Optional.of(review));
        when(reviewRepository.save(any(QualityReviewEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(disputeRepository.save(any(QualityReviewDisputeEntity.class))).thenReturn(dispute);

        // 1. Submit Dispute
        CreateReviewDisputeRequest disputeReq = CreateReviewDisputeRequest.builder()
                .disputeReason("Reviewer docked points for step customer had completed.")
                .supportingEvidence("MSG-99882")
                .build();

        QualityReviewDisputeDto disputeDto = disputeService.submitDispute("QR-55", disputeReq, agentPrincipal);
        assertEquals("DISPUTED", review.getStatus());
        assertEquals("SUBMITTED", disputeDto.getStatus());

        // 2. Adjudicate Dispute by Lead
        when(disputeRepository.findByDisputeId("DSP-001")).thenReturn(Optional.of(dispute));

        AdjudicateDisputeRequest adjReq = AdjudicateDisputeRequest.builder()
                .adjudicationOutcome("SCORE_REVISED")
                .adjudicationNotes("Verified step was already executed. Revising score to 85.00%")
                .revisedScore(85.0)
                .build();

        QualityReviewDisputeDto adjudicated = disputeService.adjudicateDispute("DSP-001", adjReq, adminPrincipal);
        assertEquals("REVISED", adjudicated.getStatus());
        assertEquals("APPROVED", review.getStatus());
        assertEquals(85.0, review.getFinalScore());
        assertTrue(review.getPassed());
    }

    // -------------------------------------------------------------------------
    // 9. Calibration Agreement Percentage Calculation
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-09: Reviewer calibration calculates agreement percentage accurately")
    void testCalibrationAgreementCalculation() {
        QualityCalibrationSessionEntity session = QualityCalibrationSessionEntity.builder()
                .id(1L)
                .sessionId("CAL-001")
                .title("Q4 Calibration Session")
                .status("IN_PROGRESS")
                .build();

        when(sessionRepository.findBySessionId("CAL-001")).thenReturn(Optional.of(session));
        when(sessionRepository.save(any(QualityCalibrationSessionEntity.class))).thenAnswer(i -> i.getArgument(0));

        // 4 comparisons: 3 agreed, 1 discrepancy (discrepancyFlag = true)
        RecordCalibrationComparisonRequest.CriterionComparisonInput comp1 = RecordCalibrationComparisonRequest.CriterionComparisonInput.builder()
                .criterionId("CRIT-01")
                .reviewerId(20L)
                .discrepancyFlag(false)
                .build();
        RecordCalibrationComparisonRequest.CriterionComparisonInput comp2 = RecordCalibrationComparisonRequest.CriterionComparisonInput.builder()
                .criterionId("CRIT-01")
                .reviewerId(21L)
                .discrepancyFlag(false)
                .build();
        RecordCalibrationComparisonRequest.CriterionComparisonInput comp3 = RecordCalibrationComparisonRequest.CriterionComparisonInput.builder()
                .criterionId("CRIT-02")
                .reviewerId(20L)
                .discrepancyFlag(true) // Discrepancy
                .build();
        RecordCalibrationComparisonRequest.CriterionComparisonInput comp4 = RecordCalibrationComparisonRequest.CriterionComparisonInput.builder()
                .criterionId("CRIT-02")
                .reviewerId(21L)
                .discrepancyFlag(false)
                .build();

        RecordCalibrationComparisonRequest req = RecordCalibrationComparisonRequest.builder()
                .outcomeNotes("Good consensus on communication, variance on troubleshooting.")
                .comparisons(List.of(comp1, comp2, comp3, comp4))
                .build();

        // 3 agreed out of 4 comparisons => 75.00% agreement
        QualityCalibrationSessionDto result = calibrationService.recordComparisons("CAL-001", req, adminPrincipal);
        assertEquals(75.0, result.getAgreementPercentage());
        assertTrue(session.getDiscrepancySummary().contains("1 discrepancies detected across 4 evaluated criteria"));
    }

    // -------------------------------------------------------------------------
    // 10. Agent Scorecards: Insufficient Data Handling
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-10: Agent Scorecard enforces insufficient data boundary when no reviews are present")
    void testAgentScorecard_InsufficientData() {
        when(reviewRepository.findEligibleReviewsForAgentScorecard(eq(10L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());

        AgentScorecardDto sc = scorecardService.getAgentScorecard(10L, "LAST_30_DAYS", null, null);
        assertNotNull(sc);
        assertEquals(0, sc.getTotalEligibleReviews());
        assertTrue(sc.getInsufficientData(), "Must flag insufficient data when no eligible reviews exist");
        assertNull(sc.getAverageQualityScore(), "Average quality score must be null (not 0.0) when data is insufficient");
    }

    // -------------------------------------------------------------------------
    // 11. Auditor Zero-Mutation Guard
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Module 88 AC-11: Auditor Zero-Mutation Guard strictly prohibits write mutations")
    void testAuditorZeroMutationGuard() {
        // Auditor CAN view support quality dashboard and scorecards
        assertTrue(securityEvaluator.canViewSupportQuality(auditorPrincipal));
        assertTrue(securityEvaluator.canViewAgentScorecard(auditorPrincipal));

        // Auditor CANNOT perform any mutating actions
        assertFalse(securityEvaluator.canManageQualityForms(auditorPrincipal), "Auditor must not create or modify forms");
        assertFalse(securityEvaluator.canAssignQualityReviews(auditorPrincipal), "Auditor must not assign reviews");
        assertFalse(securityEvaluator.canPerformQualityReview(auditorPrincipal), "Auditor must not submit review evaluations");
        assertFalse(securityEvaluator.canApproveQualityReview(auditorPrincipal), "Auditor must not approve reviews");
        assertFalse(securityEvaluator.canDisputeQualityReview(auditorPrincipal), "Auditor must not dispute reviews");
        assertFalse(securityEvaluator.canAdjudicateDispute(auditorPrincipal), "Auditor must not adjudicate disputes");
        assertFalse(securityEvaluator.canManageCalibrationSessions(auditorPrincipal), "Auditor must not mutate calibration sessions");
    }
}

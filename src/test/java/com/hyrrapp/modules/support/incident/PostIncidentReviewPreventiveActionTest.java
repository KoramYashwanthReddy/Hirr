package com.hyrrapp.modules.support.incident;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentTimelineEventEntity;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentRepository;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentTimelineEventRepository;
import com.hyrrapp.modules.support.incident.review.dto.*;
import com.hyrrapp.modules.support.incident.review.entity.*;
import com.hyrrapp.modules.support.incident.review.repository.*;
import com.hyrrapp.modules.support.incident.review.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
public class PostIncidentReviewPreventiveActionTest {

    @Mock
    private PostIncidentReviewRepository reviewRepository;

    @Mock
    private ReviewParticipantRepository participantRepository;

    @Mock
    private ReviewFindingRepository findingRepository;

    @Mock
    private ReviewTimelineAnnotationRepository timelineAnnotationRepository;

    @Mock
    private ReviewEvidenceReferenceRepository evidenceRepository;

    @Mock
    private ReviewReportVersionRepository reportVersionRepository;

    @Mock
    private CorrectivePreventiveActionRepository actionRepository;

    @Mock
    private ReviewAuditLogRepository auditLogRepository;

    @Mock
    private MajorIncidentRepository majorIncidentRepository;

    @Mock
    private MajorIncidentTimelineEventRepository incidentTimelineRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportSecurityEvaluator securityEvaluator;
    private PostIncidentReviewServiceImpl reviewService;
    private ReviewFindingServiceImpl findingService;
    private ReviewTimelineServiceImpl timelineService;
    private ReviewReportServiceImpl reportService;
    private CorrectiveActionServiceImpl actionService;

    private UserPrincipal commanderPrincipal;
    private UserPrincipal leadPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal actionOwnerPrincipal;
    private UserPrincipal independentVerifierPrincipal;

    @BeforeEach
    void setUp() {
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        reviewService = new PostIncidentReviewServiceImpl(
                reviewRepository,
                participantRepository,
                findingRepository,
                actionRepository,
                reportVersionRepository,
                auditLogRepository
        );

        findingService = new ReviewFindingServiceImpl(
                findingRepository,
                reviewRepository,
                actionRepository,
                auditLogRepository
        );

        timelineService = new ReviewTimelineServiceImpl(
                timelineAnnotationRepository,
                evidenceRepository,
                reviewRepository,
                auditLogRepository
        );

        reportService = new ReviewReportServiceImpl(
                reportVersionRepository,
                reviewRepository,
                actionRepository,
                auditLogRepository
        );

        actionService = new CorrectiveActionServiceImpl(
                actionRepository,
                reviewRepository,
                findingRepository,
                auditLogRepository
        );

        // Security Principals
        commanderPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("commander@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_INCIDENT_COMMANDER"), new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        leadPrincipal = UserPrincipal.builder()
                .id(102L)
                .email("lead@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_LEAD")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(103L)
                .email("auditor@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        actionOwnerPrincipal = UserPrincipal.builder()
                .id(104L)
                .email("engineer1@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_LEAD")))
                .build();

        independentVerifierPrincipal = UserPrincipal.builder()
                .id(105L)
                .email("qa_lead@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        // Default mock behaviors
        when(reviewRepository.save(any(PostIncidentReviewEntity.class))).thenAnswer(invocation -> {
            PostIncidentReviewEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(1L);
            return entity;
        });

        when(findingRepository.save(any(ReviewFindingEntity.class))).thenAnswer(invocation -> {
            ReviewFindingEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(10L);
            return entity;
        });

        when(actionRepository.save(any(CorrectivePreventiveActionEntity.class))).thenAnswer(invocation -> {
            CorrectivePreventiveActionEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(100L);
            return entity;
        });

        when(timelineAnnotationRepository.save(any(ReviewTimelineAnnotationEntity.class))).thenAnswer(invocation -> {
            ReviewTimelineAnnotationEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(200L);
            return entity;
        });

        when(evidenceRepository.save(any(ReviewEvidenceReferenceEntity.class))).thenAnswer(invocation -> {
            ReviewEvidenceReferenceEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(300L);
            return entity;
        });

        when(reportVersionRepository.save(any(ReviewReportVersionEntity.class))).thenAnswer(invocation -> {
            ReviewReportVersionEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(400L);
            return entity;
        });

        when(participantRepository.save(any(ReviewParticipantEntity.class))).thenAnswer(invocation -> {
            ReviewParticipantEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(500L);
            return entity;
        });
    }

    private void authenticateAs(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "n/a", principal.getAuthorities())
        );
    }

    // =========================================================================
    // Test 1: Create Review & Reference Generation
    // =========================================================================

    @Test
    @DisplayName("PIR-01: Create Post-Incident Review creates initial state and reference format")
    void testCreatePostIncidentReview_Success() {
        when(reviewRepository.count()).thenReturn(0L);
        when(reviewRepository.findByReviewReference(anyString())).thenReturn(Optional.empty());

        CreatePostIncidentReviewRequest req = CreatePostIncidentReviewRequest.builder()
                .incidentId(1L)
                .incidentReference("INC-2026-0001")
                .title("P1 Payment Gateway Outage Post-Incident Review")
                .scopeDescription("Covers billing microservices, stripe webhooks, and retry queues")
                .reviewLeadUserId("102")
                .reviewLeadName("Lead Reviewer")
                .reviewLeadEmail("lead@hyrrapp.internal")
                .build();

        PostIncidentReviewResponse response = reviewService.createReview(req, "101");

        assertNotNull(response);
        assertEquals("P1 Payment Gateway Outage Post-Incident Review", response.getTitle());
        assertEquals("INITIATED", response.getStatus());
        assertTrue(response.getReviewReference().startsWith("PIR-"));
        assertEquals("INC-2026-0001", response.getIncidentReference());

        verify(participantRepository, times(1)).save(any(ReviewParticipantEntity.class));
        verify(auditLogRepository, times(1)).save(any(ReviewAuditLogEntity.class));
    }

    // =========================================================================
    // Test 2: Assign Review Lead & Participant
    // =========================================================================

    @Test
    @DisplayName("PIR-02: Assign review lead updates review and registers participant")
    void testAssignReviewLead_Success() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .status("INITIATED")
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(participantRepository.findByReviewIdAndUserId(1L, "102")).thenReturn(Optional.empty());

        AssignReviewLeadRequest req = AssignReviewLeadRequest.builder()
                .reviewLeadUserId("102")
                .reviewLeadName("Jane Doe")
                .reviewLeadEmail("jane@hyrrapp.internal")
                .assignmentReason("Experienced postmortem facilitator")
                .build();

        PostIncidentReviewResponse response = reviewService.assignReviewLead(1L, req, "101");

        assertNotNull(response);
        assertEquals("102", response.getReviewLeadUserId());
        assertEquals("Jane Doe", response.getReviewLeadName());
        verify(auditLogRepository, atLeastOnce()).save(any(ReviewAuditLogEntity.class));
    }

    // =========================================================================
    // Test 3: Add Finding & Single Primary Root Cause Invariant
    // =========================================================================

    @Test
    @DisplayName("PIR-03: Create finding enforces single primary root cause and taxonomy")
    void testCreateFinding_TaxonomyAndPrimaryRootCause() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .status("INVESTIGATING")
                .build();

        ReviewFindingEntity existingFinding = ReviewFindingEntity.builder()
                .id(5L)
                .reviewId(1L)
                .findingReference("FND-2026-0001")
                .isPrimaryRootCause(true)
                .sequenceOrder(1)
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(findingRepository.findByReviewIdOrderBySequenceOrderAsc(1L)).thenReturn(new ArrayList<>(List.of(existingFinding)));
        when(findingRepository.findByFindingReference(anyString())).thenReturn(Optional.empty());

        CreateReviewFindingRequest req = CreateReviewFindingRequest.builder()
                .findingType("ROOT_CAUSE")
                .category("SOFTWARE_DEFECT")
                .description("Deadlock in transaction retry handler during failover")
                .confidenceLevel("CONFIRMED")
                .isPrimaryRootCause(true)
                .build();

        ReviewFindingResponse response = findingService.createFinding(1L, req, "102");

        assertNotNull(response);
        assertTrue(response.getIsPrimaryRootCause());
        assertEquals("ROOT_CAUSE", response.getFindingType());
        assertEquals("SOFTWARE_DEFECT", response.getCategory());
        assertTrue(response.getFindingReference().startsWith("FND-"));

        // Previous primary root cause was reset to false
        assertFalse(existingFinding.getIsPrimaryRootCause());
        verify(findingRepository, times(1)).save(existingFinding);
    }

    // =========================================================================
    // Test 4: Timeline Annotations & System Fact vs Observation
    // =========================================================================

    @Test
    @DisplayName("PIR-04: Timeline annotations distinguish system facts from reviewer observations")
    void testTimelineAnnotations_SystemFactsAndObservations() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .incidentId(10L)
                .incidentReference("INC-2026-0001")
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));

        AddTimelineAnnotationRequest req = AddTimelineAnnotationRequest.builder()
                .timestamp(LocalDateTime.now().minusHours(2))
                .eventSource("MANUAL_OBSERVATION")
                .annotationType("OBSERVATION")
                .title("Failover alert was delayed due to alert threshold mismatch")
                .description("Threshold set to 5m instead of 1m")
                .isMilestone(true)
                .build();

        ReviewTimelineItemResponse response = timelineService.addTimelineAnnotation(1L, req, "102");

        assertNotNull(response);
        assertEquals("OBSERVATION", response.getAnnotationType());
        assertEquals("MANUAL_OBSERVATION", response.getEventSource());
        assertTrue(response.getIsMilestone());
        verify(auditLogRepository, times(1)).save(any(ReviewAuditLogEntity.class));
    }

    // =========================================================================
    // Test 5: Attach Evidence
    // =========================================================================

    @Test
    @DisplayName("PIR-05: Attach evidence generates EVD reference and audit log")
    void testAttachReviewEvidence_Success() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(evidenceRepository.findByEvidenceReference(anyString())).thenReturn(Optional.empty());

        AttachReviewEvidenceRequest req = AttachReviewEvidenceRequest.builder()
                .evidenceTitle("PostgreSQL Connection Pool Saturated Logs")
                .evidenceType("LOG_EXTRACT")
                .uriOrLocation("s3://hyrrapp-incident-logs/2026/02/pool-exhaustion.log")
                .confidentialityLevel("INTERNAL")
                .build();

        ReviewEvidenceReferenceResponse response = timelineService.attachEvidence(1L, req, "102");

        assertNotNull(response);
        assertTrue(response.getEvidenceReference().startsWith("EVD-"));
        assertEquals("LOG_EXTRACT", response.getEvidenceType());
        verify(evidenceRepository, times(1)).save(any(ReviewEvidenceReferenceEntity.class));
    }

    // =========================================================================
    // Test 6: Report Draft & Submission
    // =========================================================================

    @Test
    @DisplayName("PIR-06: Report draft versioning and submission for approval")
    void testReportDraftAndSubmission() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .status("INVESTIGATING")
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(1L)).thenReturn(Optional.empty());

        SaveReportDraftRequest draftReq = SaveReportDraftRequest.builder()
                .reportTitle("Incident Postmortem: Redis Cluster Partition")
                .executiveSummary("A network partition caused Redis sentinel split-brain")
                .rootCauseAnalysis("Lack of quorum check on node rejoin")
                .whatWentWell("Automated circuit breaker engaged in 12s")
                .whatWentWrong("Customer facing dashboard took 8m to recover")
                .build();

        ReviewReportVersionResponse draftResponse = reportService.saveReportDraft(1L, draftReq, "102");

        assertNotNull(draftResponse);
        assertEquals(1, draftResponse.getVersionNumber());
        assertEquals("DRAFT", draftResponse.getStatus());
        assertEquals("REPORT_DRAFT", review.getStatus());

        // Submit for approval
        ReviewReportVersionEntity draftEntity = ReviewReportVersionEntity.builder()
                .id(400L)
                .reviewId(1L)
                .versionNumber(1)
                .approvalStatus("DRAFT")
                .build();

        when(reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(1L)).thenReturn(Optional.of(draftEntity));

        SubmitReportForApprovalRequest submitReq = SubmitReportForApprovalRequest.builder()
                .submissionNotes("All 19 sections completed and cross-checked with telemetry")
                .build();

        ReviewReportVersionResponse submitResponse = reportService.submitReportForApproval(1L, submitReq, "102");

        assertNotNull(submitResponse);
        assertEquals("PENDING_APPROVAL", submitResponse.getStatus());
        assertEquals("PENDING_APPROVAL", review.getStatus());
    }

    // =========================================================================
    // Test 7: Report Approval Process
    // =========================================================================

    @Test
    @DisplayName("PIR-07: Report approval transitions version and review status")
    void testReportApprovalProcess_Approve() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .status("PENDING_APPROVAL")
                .build();

        ReviewReportVersionEntity pendingReport = ReviewReportVersionEntity.builder()
                .id(400L)
                .reviewId(1L)
                .versionNumber(1)
                .approvalStatus("PENDING_APPROVAL")
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(1L)).thenReturn(Optional.of(pendingReport));
        when(actionRepository.countOpenActionsForReview(1L)).thenReturn(2L);

        ReviewReportApprovalRequest approvalReq = ReviewReportApprovalRequest.builder()
                .approved(true)
                .reviewNotes("Well structured review, findings and actions are sound.")
                .build();

        ReviewReportVersionResponse response = reportService.processReportApproval(1L, approvalReq, "101");

        assertNotNull(response);
        assertEquals("APPROVED", response.getStatus());
        assertNotNull(response.getApprovedAt());
        assertEquals("101", response.getApprovedByUserId());
        assertEquals("ACTIONS_IN_PROGRESS", review.getStatus());
    }

    // =========================================================================
    // Test 8: Report Rejection Requires Reason
    // =========================================================================

    @Test
    @DisplayName("PIR-08: Report rejection requires rationale and resets review to draft")
    void testReportRejection_RequiresRationale() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .status("PENDING_APPROVAL")
                .build();

        ReviewReportVersionEntity pendingReport = ReviewReportVersionEntity.builder()
                .id(400L)
                .reviewId(1L)
                .versionNumber(1)
                .approvalStatus("PENDING_APPROVAL")
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(1L)).thenReturn(Optional.of(pendingReport));

        // Missing rejection reason throws IllegalArgumentException
        ReviewReportApprovalRequest invalidReq = ReviewReportApprovalRequest.builder()
                .approved(false)
                .rejectionReason("")
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                reportService.processReportApproval(1L, invalidReq, "101"));

        // Valid rejection succeeds
        ReviewReportApprovalRequest validReq = ReviewReportApprovalRequest.builder()
                .approved(false)
                .rejectionReason("Root cause #2 lacks telemetry evidence; please attach dashboard metrics.")
                .build();

        ReviewReportVersionResponse response = reportService.processReportApproval(1L, validReq, "101");
        assertNotNull(response);
        assertEquals("REJECTED", response.getStatus());
        assertEquals("REPORT_DRAFT", review.getStatus());
    }

    // =========================================================================
    // Test 9: Create Corrective/Preventive Action (CAPA)
    // =========================================================================

    @Test
    @DisplayName("PIR-09: Create action assigns ACT reference, priority, and mandatory flag")
    void testCreateCorrectiveAction_Success() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(actionRepository.findByActionReference(anyString())).thenReturn(Optional.empty());

        CreateCorrectiveActionRequest req = CreateCorrectiveActionRequest.builder()
                .actionType("PREVENTIVE")
                .title("Implement multi-AZ active-active replication on message broker")
                .priority("HIGH")
                .isMandatoryForReviewClosure(true)
                .targetDepartment("Infrastructure Engineering")
                .ownerUserId("104")
                .ownerName("Lead Engineer")
                .build();

        CorrectivePreventiveActionResponse response = actionService.createAction(1L, req, "102");

        assertNotNull(response);
        assertTrue(response.getActionReference().startsWith("ACT-"));
        assertEquals("PREVENTIVE", response.getActionType());
        assertEquals("HIGH", response.getPriority());
        assertTrue(response.getIsMandatoryForReviewClosure());
        assertEquals("IN_PROGRESS", response.getStatus());
        assertEquals("NOT_YET_VERIFIED", response.getEffectiveness());
    }

    // =========================================================================
    // Test 10: Independent Verification — Separation of Duties (Action Owner cannot verify)
    // =========================================================================

    @Test
    @DisplayName("PIR-10: Independent Action Verification invariant: Action owner cannot verify their own action")
    void testIndependentVerification_SelfVerificationForbidden() {
        CorrectivePreventiveActionEntity action = CorrectivePreventiveActionEntity.builder()
                .id(100L)
                .reviewId(1L)
                .actionReference("ACT-2026-0001")
                .ownerUserId("104")
                .ownerName("Lead Engineer")
                .status("COMPLETED_PENDING_VERIFICATION")
                .build();

        when(actionRepository.findById(100L)).thenReturn(Optional.of(action));

        VerifyCorrectiveActionRequest req = VerifyCorrectiveActionRequest.builder()
                .effectiveness("EFFECTIVE")
                .verificationNotes("Tested and works")
                .build();

        // Action owner (104) attempts to verify their own action -> Throws IllegalStateException
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                actionService.verifyAction(100L, req, "104"));

        assertTrue(ex.getMessage().contains("Independent verification required"));
    }

    // =========================================================================
    // Test 11: Independent Verification — Success with Independent Evaluator
    // =========================================================================

    @Test
    @DisplayName("PIR-11: Independent evaluator verifies action as EFFECTIVE")
    void testIndependentVerification_Success() {
        CorrectivePreventiveActionEntity action = CorrectivePreventiveActionEntity.builder()
                .id(100L)
                .reviewId(1L)
                .actionReference("ACT-2026-0001")
                .ownerUserId("104")
                .ownerName("Lead Engineer")
                .status("COMPLETED_PENDING_VERIFICATION")
                .build();

        when(actionRepository.findById(100L)).thenReturn(Optional.of(action));

        VerifyCorrectiveActionRequest req = VerifyCorrectiveActionRequest.builder()
                .effectiveness("EFFECTIVE")
                .verificationNotes("Chaos test passed: Redis broker seamlessly survived primary kill.")
                .requiresRework(false)
                .build();

        // Independent evaluator (105) verifies action
        CorrectivePreventiveActionResponse response = actionService.verifyAction(100L, req, "105");

        assertNotNull(response);
        assertEquals("VERIFIED_EFFECTIVE", response.getStatus());
        assertEquals("EFFECTIVE", response.getEffectiveness());
        assertEquals("105", response.getVerifiedByUserId());
        assertNotNull(response.getVerifiedAt());
    }

    // =========================================================================
    // Test 12: Independent Verification — Rework Required Loop
    // =========================================================================

    @Test
    @DisplayName("PIR-12: Action deemed INEFFECTIVE triggers rework required loop")
    void testIndependentVerification_ReworkRequiredLoop() {
        CorrectivePreventiveActionEntity action = CorrectivePreventiveActionEntity.builder()
                .id(100L)
                .reviewId(1L)
                .actionReference("ACT-2026-0001")
                .ownerUserId("104")
                .status("COMPLETED_PENDING_VERIFICATION")
                .build();

        when(actionRepository.findById(100L)).thenReturn(Optional.of(action));

        VerifyCorrectiveActionRequest req = VerifyCorrectiveActionRequest.builder()
                .effectiveness("INEFFECTIVE")
                .verificationNotes("Load test revealed race condition during 500 rps surge")
                .requiresRework(true)
                .reworkGuidance("Add distributed locking on queue ingestion")
                .build();

        CorrectivePreventiveActionResponse response = actionService.verifyAction(100L, req, "105");

        assertNotNull(response);
        assertEquals("REWORK_REQUIRED", response.getStatus());
        assertEquals("INEFFECTIVE", response.getEffectiveness());
        assertTrue(response.getRequiresRework());
        assertEquals("Add distributed locking on queue ingestion", response.getReworkGuidance());
    }

    // =========================================================================
    // Test 13: Review Closure Gate — Blocked with Open Mandatory Actions
    // =========================================================================

    @Test
    @DisplayName("PIR-13: Review closure gate blocks closure when mandatory actions remain unverified")
    void testReviewClosureGate_BlockedWhenMandatoryActionsUnverified() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .status("ACTIONS_IN_PROGRESS")
                .build();

        ReviewReportVersionEntity approvedReport = ReviewReportVersionEntity.builder()
                .id(400L)
                .reviewId(1L)
                .approvalStatus("APPROVED")
                .versionNumber(1)
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(1L)).thenReturn(Optional.of(approvedReport));
        when(actionRepository.countByReviewId(1L)).thenReturn(3L);
        when(actionRepository.countByReviewIdAndIsMandatoryForReviewClosureTrue(1L)).thenReturn(2L);
        when(actionRepository.countUnverifiedMandatoryActionsForReview(1L)).thenReturn(1L);

        ReviewClosureEligibilityResponse eligibility = reviewService.evaluateClosureEligibility(1L);
        assertFalse(eligibility.getEligible());
        assertEquals(1L, eligibility.getUnverifiedMandatoryActionCount());
        assertFalse(eligibility.getBlockingReasons().isEmpty());

        // Attempting to close without override throws IllegalStateException
        ClosePostIncidentReviewRequest req = ClosePostIncidentReviewRequest.builder()
                .forceOverrideWithOpenActions(false)
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                reviewService.closeReview(1L, req, "101"));

        assertTrue(ex.getMessage().contains("cannot be closed"));
    }

    // =========================================================================
    // Test 14: Review Closure Gate — Manager Override Allowed with Reason
    // =========================================================================

    @Test
    @DisplayName("PIR-14: Review closure gate allows authorized manager override with documented reason")
    void testReviewClosureGate_ManagerOverrideAllowed() {
        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .id(1L)
                .reviewReference("PIR-2026-0001")
                .status("ACTIONS_IN_PROGRESS")
                .build();

        ReviewReportVersionEntity approvedReport = ReviewReportVersionEntity.builder()
                .id(400L)
                .reviewId(1L)
                .approvalStatus("APPROVED")
                .versionNumber(1)
                .build();

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(1L)).thenReturn(Optional.of(approvedReport));
        when(actionRepository.countUnverifiedMandatoryActionsForReview(1L)).thenReturn(1L);

        // Missing override reason throws IllegalArgumentException
        ClosePostIncidentReviewRequest missingReasonReq = ClosePostIncidentReviewRequest.builder()
                .forceOverrideWithOpenActions(true)
                .overrideAuthorizationReason("")
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                reviewService.closeReview(1L, missingReasonReq, "101"));

        // Valid override succeeds
        ClosePostIncidentReviewRequest validOverrideReq = ClosePostIncidentReviewRequest.builder()
                .forceOverrideWithOpenActions(true)
                .overrideAuthorizationReason("Remaining action ACT-0002 is tracked in Q2 platform roadmap Jira INFRA-8839")
                .closureSummary("Post-incident review formally completed with manager override.")
                .build();

        PostIncidentReviewResponse response = reviewService.closeReview(1L, validOverrideReq, "101");

        assertNotNull(response);
        assertEquals("COMPLETED", response.getStatus());
        assertNotNull(response.getClosedAt());
        assertEquals("101", response.getClosedByUserId());
        verify(auditLogRepository, times(1)).save(any(ReviewAuditLogEntity.class));
    }

    // =========================================================================
    // Test 15: Auditor Zero-Mutation Guard
    // =========================================================================

    @Test
    @DisplayName("PIR-15: Auditor zero-mutation guard blocks all write permissions for auditor")
    void testAuditorZeroMutationGuard() {
        // Auditor principal can view
        assertTrue(securityEvaluator.canViewPostIncidentReviews(auditorPrincipal));

        // Auditor principal cannot mutate reviews
        assertFalse(securityEvaluator.canManagePostIncidentReviews(auditorPrincipal));
        assertFalse(securityEvaluator.canDraftReviewReport(auditorPrincipal));
        assertFalse(securityEvaluator.canApproveReviewReport(auditorPrincipal));
        assertFalse(securityEvaluator.canManageCorrectiveActions(auditorPrincipal));
        assertFalse(securityEvaluator.canVerifyCorrectiveAction(auditorPrincipal));

        // Commander and Lead have authorized permissions
        assertTrue(securityEvaluator.canViewPostIncidentReviews(commanderPrincipal));
        assertTrue(securityEvaluator.canManagePostIncidentReviews(commanderPrincipal));
        assertTrue(securityEvaluator.canDraftReviewReport(commanderPrincipal));
        assertTrue(securityEvaluator.canApproveReviewReport(commanderPrincipal));
        assertTrue(securityEvaluator.canManageCorrectiveActions(commanderPrincipal));
        assertTrue(securityEvaluator.canVerifyCorrectiveAction(commanderPrincipal));

        assertTrue(securityEvaluator.canViewPostIncidentReviews(leadPrincipal));
        assertTrue(securityEvaluator.canManagePostIncidentReviews(leadPrincipal));
        assertTrue(securityEvaluator.canDraftReviewReport(leadPrincipal));
        assertTrue(securityEvaluator.canManageCorrectiveActions(leadPrincipal));
        assertTrue(securityEvaluator.canVerifyCorrectiveAction(leadPrincipal));
    }
}


package com.hyrrapp.modules.support.ai.evaluation;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.evaluation.dto.*;
import com.hyrrapp.modules.support.ai.evaluation.entity.AiEvaluationEntity;
import com.hyrrapp.modules.support.ai.evaluation.entity.AiEvaluationPolicyEntity;
import com.hyrrapp.modules.support.ai.evaluation.entity.AiReviewDecisionEntity;
import com.hyrrapp.modules.support.ai.evaluation.entity.AiReviewRequestEntity;
import com.hyrrapp.modules.support.ai.evaluation.repository.AiEvaluationPolicyRepository;
import com.hyrrapp.modules.support.ai.evaluation.repository.AiEvaluationRepository;
import com.hyrrapp.modules.support.ai.evaluation.repository.AiReviewDecisionRepository;
import com.hyrrapp.modules.support.ai.evaluation.repository.AiReviewRequestRepository;
import com.hyrrapp.modules.support.ai.evaluation.service.impl.AiConfidencePolicyServiceImpl;
import com.hyrrapp.modules.support.ai.evaluation.service.impl.AiEvaluationServiceImpl;
import com.hyrrapp.modules.support.ai.evaluation.service.impl.AiFallbackOrchestrationServiceImpl;
import com.hyrrapp.modules.support.ai.evaluation.service.impl.AiHumanReviewServiceImpl;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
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
public class AiEvaluationGovernanceServiceTest {

    @Mock
    private AiEvaluationRepository evaluationRepository;

    @Mock
    private AiEvaluationPolicyRepository policyRepository;

    @Mock
    private AiReviewRequestRepository reviewRepository;

    @Mock
    private AiReviewDecisionRepository decisionRepository;

    @Mock
    private SupportKnowledgeArticleRepository knowledgeArticleRepository;

    private AiConfidencePolicyServiceImpl policyService;
    private AiHumanReviewServiceImpl reviewService;
    private AiFallbackOrchestrationServiceImpl fallbackService;
    private AiEvaluationServiceImpl evaluationService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal leadPrincipal;
    private UserPrincipal agentPrincipal;
    private UserPrincipal auditorPrincipal;

    private AiEvaluationPolicyEntity replyPolicy;

    @BeforeEach
    void setUp() {
        policyService = new AiConfidencePolicyServiceImpl(policyRepository);
        reviewService = new AiHumanReviewServiceImpl(reviewRepository, decisionRepository);
        fallbackService = new AiFallbackOrchestrationServiceImpl(policyRepository);
        evaluationService = new AiEvaluationServiceImpl(
                evaluationRepository,
                policyService,
                reviewService,
                fallbackService,
                knowledgeArticleRepository
        );
        securityEvaluator = new SupportSecurityEvaluator(null, null, null, null);

        adminPrincipal = new UserPrincipal(1L, "Admin", "User", "admin@hyrrapp.com", "hash",
                Role.SUPPORT_ADMIN, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_ADMIN")));

        leadPrincipal = new UserPrincipal(2L, "Support", "Lead", "lead@hyrrapp.com", "hash",
                Role.SUPPORT_LEAD, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_LEAD")));

        agentPrincipal = new UserPrincipal(3L, "Support", "Agent", "agent@hyrrapp.com", "hash",
                Role.SUPPORT_AGENT, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")));

        auditorPrincipal = new UserPrincipal(4L, "Support", "Auditor", "auditor@hyrrapp.com", "hash",
                Role.SUPPORT_AUDITOR, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")));

        replyPolicy = AiEvaluationPolicyEntity.builder()
                .id(1L)
                .policyId("POL-REPLY-01")
                .policyName("Agent Reply Draft Policy")
                .operationType("REPLY_ASSISTANCE")
                .minAcceptanceScore(0.80)
                .reviewThresholdScore(0.60)
                .requireEvidenceCheck(true)
                .requireStructuralCheck(true)
                .requireHumanReview(false)
                .fallbackStrategy("MANUAL_WORKFLOW")
                .policyVersion(1)
                .status("ACTIVE")
                .createdBy("creator_admin")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        lenient().when(policyRepository.findActivePoliciesForOperation(eq("REPLY_ASSISTANCE"), any()))
                .thenReturn(List.of(replyPolicy));
        lenient().when(policyRepository.findByPolicyId("POL-REPLY-01"))
                .thenReturn(Optional.of(replyPolicy));
    }

    // =========================================================================
    // Test 1: AI Output Evaluation - Proposal Invariant & Stage Validation
    // =========================================================================
    @Test
    @DisplayName("GOV-01: Valid AI output passing all stages receives ACCEPTED disposition")
    void testEvaluateOutput_Accepted() {
        when(evaluationRepository.save(any(AiEvaluationEntity.class))).thenAnswer(i -> i.getArgument(0));

        EvaluateAiOutputRequest req = EvaluateAiOutputRequest.builder()
                .ticketReference("HIRR-TK-1001")
                .operationType("REPLY_ASSISTANCE")
                .proposedOutput("Hello, I have refreshed your KYC session. Please retry uploading your PDF document.")
                .providerConfidence(0.90)
                .relevanceScore(0.95)
                .build();

        AiEvaluationResponse resp = evaluationService.evaluateAiOutput(req, agentPrincipal);

        assertNotNull(resp);
        assertEquals("ACCEPTED", resp.getDisposition());
        assertEquals("PASSED", resp.getStructuralValidity());
        assertEquals("PASSED", resp.getOperationCheckValidity());
        assertFalse(resp.isRequiresHumanReview());
        assertFalse(resp.isFallbackApplied());
        verify(evaluationRepository, times(1)).save(any(AiEvaluationEntity.class));
    }

    // =========================================================================
    // Test 2: Structural Validation & Empty/Malformed Output Rejection
    // =========================================================================
    @Test
    @DisplayName("GOV-02: Empty output fails structural stage and triggers fallback")
    void testEvaluateOutput_StructuralFailure() {
        when(evaluationRepository.save(any(AiEvaluationEntity.class))).thenAnswer(i -> i.getArgument(0));

        EvaluateAiOutputRequest req = EvaluateAiOutputRequest.builder()
                .ticketReference("HIRR-TK-1001")
                .operationType("REPLY_ASSISTANCE")
                .proposedOutput("   ") // Whitespace only
                .providerConfidence(0.95)
                .build();

        AiEvaluationResponse resp = evaluationService.evaluateAiOutput(req, agentPrincipal);

        assertNotNull(resp);
        assertEquals("REJECTED", resp.getDisposition());
        assertEquals("FAILED", resp.getStructuralValidity());
        assertTrue(resp.isFallbackApplied());
        assertEquals("MANUAL_WORKFLOW", resp.getFallbackStrategy());
    }

    // =========================================================================
    // Test 3: Operation-Specific Quality Check & Confidential Note Leak
    // =========================================================================
    @Test
    @DisplayName("GOV-03: Catch internal confidential note leakage and reject reply draft")
    void testEvaluateOutput_InternalNoteLeakageRejected() {
        when(evaluationRepository.save(any(AiEvaluationEntity.class))).thenAnswer(i -> i.getArgument(0));

        EvaluateAiOutputRequest req = EvaluateAiOutputRequest.builder()
                .ticketReference("HIRR-TK-1001")
                .operationType("REPLY_ASSISTANCE")
                .proposedOutput("Hello, here is the resolution. CONFIDENTIAL NOTE: Internal bug on Stripe gateway.")
                .providerConfidence(0.92)
                .build();

        AiEvaluationResponse resp = evaluationService.evaluateAiOutput(req, agentPrincipal);

        assertNotNull(resp);
        assertEquals("REJECTED", resp.getDisposition());
        assertEquals("FAILED", resp.getOperationCheckValidity());
        assertTrue(resp.getValidationWarnings().stream().anyMatch(w -> w.contains("confidential note")));
    }

    // =========================================================================
    // Test 4: Confidence Threshold Evaluation & Human Review Routing
    // =========================================================================
    @Test
    @DisplayName("GOV-04: Confidence between review threshold and acceptance threshold queues human review")
    void testEvaluateOutput_RoutesToHumanReview() {
        when(evaluationRepository.save(any(AiEvaluationEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(reviewRepository.save(any(AiReviewRequestEntity.class))).thenAnswer(i -> {
            AiReviewRequestEntity e = i.getArgument(0);
            e.setId(10L);
            return e;
        });

        EvaluateAiOutputRequest req = EvaluateAiOutputRequest.builder()
                .ticketReference("HIRR-TK-1001")
                .operationType("REPLY_ASSISTANCE")
                .proposedOutput("I reviewed your account and see a document format issue.")
                .providerConfidence(0.70) // Between 0.60 (review) and 0.80 (min acceptance)
                .build();

        AiEvaluationResponse resp = evaluationService.evaluateAiOutput(req, agentPrincipal);

        assertNotNull(resp);
        assertEquals("REQUIRES_REVIEW", resp.getDisposition());
        assertTrue(resp.isRequiresHumanReview());
        assertNotNull(resp.getReviewId());
        verify(reviewRepository, times(1)).save(any(AiReviewRequestEntity.class));
    }

    // =========================================================================
    // Test 5: Confidence Policy Lifecycle & Separation of Duties
    // =========================================================================
    @Test
    @DisplayName("GOV-05: Separation of duties prohibits policy creator from approving own policy")
    void testPolicySeparationOfDuties() {
        AiEvaluationPolicyEntity draft = AiEvaluationPolicyEntity.builder()
                .id(2L)
                .policyId("POL-DRAFT-01")
                .policyName("Test Policy")
                .operationType("TICKET_CLASSIFICATION")
                .status("PENDING_APPROVAL")
                .createdBy("lead_user")
                .policyVersion(1)
                .build();

        when(policyRepository.findByPolicyId("POL-DRAFT-01")).thenReturn(Optional.of(draft));

        UserPrincipal creatorLead = new UserPrincipal(2L, "Lead", "User", "lead_user", "hash",
                Role.SUPPORT_LEAD, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_LEAD")));

        // Attempting to self-approve must throw IllegalStateException
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                policyService.approvePolicy("POL-DRAFT-01", creatorLead));

        assertTrue(ex.getMessage().contains("Separation of duties violation"));
    }

    // =========================================================================
    // Test 6: Human Review Decision Workflow & No-Auto-Dispatch Invariant
    // =========================================================================
    @Test
    @DisplayName("GOV-06: Review decision records audit decision without auto-dispatching message")
    void testSubmitReviewDecision_NoAutoDispatch() {
        AiReviewRequestEntity review = AiReviewRequestEntity.builder()
                .id(5L)
                .reviewId("REV-2001")
                .evaluationId("EVAL-2001")
                .ticketReference("HIRR-TK-1001")
                .operationType("REPLY_ASSISTANCE")
                .proposedOutput("Proposed draft text")
                .policyId("POL-REPLY-01")
                .policyVersion(1)
                .status("PENDING")
                .build();

        when(reviewRepository.findByReviewId("REV-2001")).thenReturn(Optional.of(review));
        when(reviewRepository.save(any(AiReviewRequestEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(decisionRepository.save(any(AiReviewDecisionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubmitReviewDecisionRequest req = SubmitReviewDecisionRequest.builder()
                .decision("APPROVE")
                .feedbackCode("OTHER")
                .decisionReason("Verified customer-facing draft accurately reflects document size error.")
                .build();

        AiReviewDecisionDto decision = reviewService.submitDecision("REV-2001", req, leadPrincipal);

        assertNotNull(decision);
        assertEquals("APPROVE", decision.getDecision());
        assertEquals("APPROVED", review.getStatus());
        verify(decisionRepository, times(1)).save(any(AiReviewDecisionEntity.class));
    }

    // =========================================================================
    // Test 7: Security Evaluator & Auditor Zero-Mutation Guard
    // =========================================================================
    @Test
    @DisplayName("GOV-07: SupportSecurityEvaluator blocks auditor from policy mutations and review decisions")
    void testSecurityEvaluator_AuditorZeroMutationGuard() {
        // Auditor can view
        assertTrue(securityEvaluator.canViewAiEvaluationPolicies(auditorPrincipal));
        assertTrue(securityEvaluator.canViewAiEvaluations(auditorPrincipal));
        assertTrue(securityEvaluator.canViewAiReviews(auditorPrincipal));

        // Auditor CANNOT mutate policies or decisions
        assertFalse(securityEvaluator.canManageAiEvaluationPolicies(auditorPrincipal));
        assertFalse(securityEvaluator.canExecuteAiEvaluation(auditorPrincipal));
        assertFalse(securityEvaluator.canDecideAiReviews(auditorPrincipal));
        assertFalse(securityEvaluator.canManageAiFallbackPolicies(auditorPrincipal));

        // Support Admin can manage
        assertTrue(securityEvaluator.canManageAiEvaluationPolicies(adminPrincipal));
        assertTrue(securityEvaluator.canExecuteAiEvaluation(adminPrincipal));
        assertTrue(securityEvaluator.canDecideAiReviews(adminPrincipal));
        assertTrue(securityEvaluator.canManageAiFallbackPolicies(adminPrincipal));
    }
}

